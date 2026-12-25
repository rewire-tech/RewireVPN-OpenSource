// Step 26B Segment 1: production OpenVPN 3 Core JNI bridge.
//
// Exposes a small, explicitly serialized engine surface to Kotlin:
//   nativeCreate(bridge, profile) -> handle
//   nativeStart(handle)           -> 0 started / negative error
//   nativeStop(handle)            -> requests cooperative stop
//   nativeDestroy(handle)         -> stops, joins and releases the handle
//
// The bridge object receives TunBuilderBase callbacks and typed events. This
// file never logs profile text, credentials, keys or DNS queries, and never
// exposes a raw OpenVPN log stream to Java.

#include <jni.h>

#include <atomic>
#include <cctype>
#include <chrono>
#include <condition_variable>
#include <cstring>
#include <memory>
#include <mutex>
#include <string>
#include <thread>
#include <unordered_map>
#include <vector>

#include <client/ovpncli.hpp>
#include <openvpn/common/version.hpp>

// Same log wiring ovpncli.cpp uses, so packet-level protocol logging can be
// enabled at runtime for debug builds.
#ifndef OPENVPN_LOG
#define OPENVPN_LOG_CLASS openvpn::ClientAPI::LogReceiver
#define OPENVPN_LOG_INFO openvpn::ClientAPI::LogInfo
#include <openvpn/log/logthread.hpp>
#endif

#include <openvpn/log/logger.hpp>
#include <openvpn/ssl/proto.hpp>

namespace {

using openvpn::ClientAPI::Event;
using openvpn::ClientAPI::LogInfo;
using openvpn::ClientAPI::OpenVPNClient;
using openvpn::DnsOptions;

constexpr jlong kInvalidHandle = 0;
constexpr size_t kMaxProfileBytes = 1024 * 1024; // 1 MiB, above the API's 512 KiB
constexpr size_t kMaxLoggedBytes = 400;

/**
 * Returns true when a token looks like an IPv4/IPv6 literal so debug output can
 * mask it. Endpoint addresses must never reach logcat.
 */
bool looksLikeAddress(const std::string& token)
{
    if (token.empty())
        return false;
    int dots = 0;
    int colons = 0;
    for (const char ch : token)
    {
        if (ch == '.')
            ++dots;
        else if (ch == ':')
            ++colons;
        else if (!std::isxdigit(static_cast<unsigned char>(ch)) && ch != '[' && ch != ']' && ch != '%')
            return false;
    }
    return dots == 3 || colons >= 2;
}

/**
 * Redacts base64-like runs (PEM bodies, keys) and address literals from a core
 * log line before it crosses into Java. Debug builds only.
 */
std::string redact(const std::string& text)
{
    std::string out;
    out.reserve(text.size());
    size_t i = 0;
    while (i < text.size())
    {
        const unsigned char c = static_cast<unsigned char>(text[i]);
        if (std::isalnum(c) || c == '+' || c == '/' || c == '=')
        {
            size_t j = i;
            while (j < text.size())
            {
                const unsigned char d = static_cast<unsigned char>(text[j]);
                if (!(std::isalnum(d) || d == '+' || d == '/' || d == '='))
                    break;
                ++j;
            }
            if (j - i >= 32)
                out += "<redacted>";
            else
                out.append(text, i, j - i);
            i = j;
            continue;
        }
        if (c == '.' || c == ':' || c == '[' || std::isxdigit(c))
        {
            size_t j = i;
            while (j < text.size())
            {
                const unsigned char d = static_cast<unsigned char>(text[j]);
                if (!(std::isxdigit(d) || d == '.' || d == ':' || d == '[' || d == ']' || d == '%'))
                    break;
                ++j;
            }
            const std::string token = text.substr(i, j - i);
            out += looksLikeAddress(token) ? std::string("<ip>") : token;
            i = j;
            continue;
        }
        out += text[i++];
    }
    if (out.size() > kMaxLoggedBytes)
        out.resize(kMaxLoggedBytes);
    return out;
}

class AndroidOpenVpnClient final : public OpenVPNClient
{
  public:
    AndroidOpenVpnClient(JNIEnv* env, jobject bridge, bool debug_log)
        : env_(env),
          bridge_(bridge),
          debug_log_(debug_log)
    {
        jclass cls = env_->GetObjectClass(bridge_);
        if (cls == nullptr)
            return;

        m_new = env_->GetMethodID(cls, "tunBuilderNew", "()Z");
        m_set_layer = env_->GetMethodID(cls, "tunBuilderSetLayer", "(I)Z");
        m_set_remote = env_->GetMethodID(cls, "tunBuilderSetRemoteAddress", "(Ljava/lang/String;Z)Z");
        m_add_address = env_->GetMethodID(cls, "tunBuilderAddAddress", "(Ljava/lang/String;ILjava/lang/String;ZZ)Z");
        m_route_metric = env_->GetMethodID(cls, "tunBuilderSetRouteMetricDefault", "(I)Z");
        m_add_route = env_->GetMethodID(cls, "tunBuilderAddRoute", "(Ljava/lang/String;IIZ)Z");
        m_exclude_route = env_->GetMethodID(cls, "tunBuilderExcludeRoute", "(Ljava/lang/String;IIZ)Z");
        m_reroute_gw = env_->GetMethodID(cls, "tunBuilderRerouteGateway", "(ZZI)Z");
        m_dns = env_->GetMethodID(cls, "tunBuilderSetDnsOptions", "([Ljava/lang/String;[Ljava/lang/String;)Z");
        m_mtu = env_->GetMethodID(cls, "tunBuilderSetMtu", "(I)Z");
        m_session = env_->GetMethodID(cls, "tunBuilderSetSessionName", "(Ljava/lang/String;)Z");
        m_allow_family = env_->GetMethodID(cls, "tunBuilderSetAllowFamily", "(IZ)Z");
        m_allow_local_dns = env_->GetMethodID(cls, "tunBuilderSetAllowLocalDns", "(Z)Z");
        m_establish = env_->GetMethodID(cls, "tunBuilderEstablish", "()I");
        m_persist = env_->GetMethodID(cls, "tunBuilderPersist", "()Z");
        m_local_networks = env_->GetMethodID(cls, "tunBuilderGetLocalNetworks", "(Z)[Ljava/lang/String;");
        m_establish_lite = env_->GetMethodID(cls, "tunBuilderEstablishLite", "()V");
        m_teardown = env_->GetMethodID(cls, "tunBuilderTeardown", "(Z)V");
        m_protect = env_->GetMethodID(cls, "protectSocket", "(I)Z");
        m_event = env_->GetMethodID(cls, "onNativeEvent", "(Ljava/lang/String;Ljava/lang/String;ZZ)V");
        if (debug_log_)
            m_log = env_->GetMethodID(cls, "onNativeLog", "(Ljava/lang/String;)V");
        if (env_->ExceptionCheck())
            env_->ExceptionClear();

        env_->DeleteLocalRef(cls);
    }

    bool tun_builder_new() override
    {
        return callBool(m_new);
    }

    bool tun_builder_set_layer(int layer) override
    {
        return callBoolInt(m_set_layer, layer);
    }

    bool tun_builder_set_remote_address(const std::string& address, bool ipv6) override
    {
        return callBoolStringBool(m_set_remote, address, ipv6);
    }

    bool tun_builder_add_address(const std::string& address,
                                 int prefix_length,
                                 const std::string& gateway,
                                 bool ipv6,
                                 bool net30) override
    {
        if (m_add_address == nullptr)
            return false;
        jstring j_address = env_->NewStringUTF(address.c_str());
        jstring j_gateway = env_->NewStringUTF(gateway.c_str());
        if (j_address == nullptr || j_gateway == nullptr)
        {
            deleteLocal(j_address);
            deleteLocal(j_gateway);
            return false;
        }
        jboolean result = env_->CallBooleanMethod(bridge_, m_add_address, j_address, prefix_length, j_gateway,
                                                  boolToJni(ipv6), boolToJni(net30));
        deleteLocal(j_address);
        deleteLocal(j_gateway);
        return checkedBoolean(result);
    }

    bool tun_builder_set_route_metric_default(int metric) override
    {
        return callBoolInt(m_route_metric, metric);
    }

    bool tun_builder_add_route(const std::string& address, int prefix_length, int metric, bool ipv6) override
    {
        if (m_add_route == nullptr)
            return false;
        jstring j_address = env_->NewStringUTF(address.c_str());
        if (j_address == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, m_add_route, j_address, prefix_length, metric, boolToJni(ipv6));
        deleteLocal(j_address);
        return checkedBoolean(result);
    }

    bool tun_builder_exclude_route(const std::string& address, int prefix_length, int metric, bool ipv6) override
    {
        if (m_exclude_route == nullptr)
            return false;
        jstring j_address = env_->NewStringUTF(address.c_str());
        if (j_address == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, m_exclude_route, j_address, prefix_length, metric, boolToJni(ipv6));
        deleteLocal(j_address);
        return checkedBoolean(result);
    }

    bool tun_builder_reroute_gw(bool ipv4, bool ipv6, unsigned int flags) override
    {
        return callBoolTwoBoolInt(m_reroute_gw, ipv4, ipv6, static_cast<jint>(flags));
    }

    bool tun_builder_set_dns_options(const DnsOptions& dns) override
    {
        if (m_dns == nullptr)
            return false;

        std::vector<std::string> servers;
        std::vector<std::string> domains;

        for (const auto& entry : dns.servers)
        {
            const auto& server = entry.second;
            // Android's Builder accepts plain numeric DNS servers on port 53 only.
            if (server.transport != openvpn::DnsServer::Transport::Plain
                && server.transport != openvpn::DnsServer::Transport::Unset)
                return false;
            for (const auto& address : server.addresses)
            {
                if (address.port != 0 && address.port != 53)
                    return false;
                servers.push_back(address.address);
            }
        }
        for (const auto& domain : dns.search_domains)
            domains.push_back(domain.domain);

        jobjectArray server_array = stringsToArray(servers);
        jobjectArray domain_array = stringsToArray(domains);
        if (server_array == nullptr || domain_array == nullptr)
        {
            deleteLocal(server_array);
            deleteLocal(domain_array);
            return false;
        }
        jboolean result = env_->CallBooleanMethod(bridge_, m_dns, server_array, domain_array);
        deleteLocal(server_array);
        deleteLocal(domain_array);
        return checkedBoolean(result);
    }

    bool tun_builder_set_mtu(int mtu) override
    {
        return callBoolInt(m_mtu, mtu);
    }

    bool tun_builder_set_session_name(const std::string& name) override
    {
        return callBoolString(m_session, name);
    }

    bool tun_builder_add_proxy_bypass(const std::string&) override
    {
        return false;
    }

    bool tun_builder_set_proxy_auto_config_url(const std::string&) override
    {
        return false;
    }

    bool tun_builder_set_proxy_http(const std::string&, int) override
    {
        return false;
    }

    bool tun_builder_set_proxy_https(const std::string&, int) override
    {
        return false;
    }

    bool tun_builder_add_wins_server(const std::string&) override
    {
        return true;
    }

    bool tun_builder_set_allow_family(int af, bool allow) override
    {
        return callBoolIntBool(m_allow_family, af, allow);
    }

    bool tun_builder_set_allow_local_dns(bool allow) override
    {
        if (m_allow_local_dns == nullptr)
            return true;
        jboolean result = env_->CallBooleanMethod(bridge_, m_allow_local_dns, boolToJni(allow));
        return checkedBoolean(result);
    }

    int tun_builder_establish() override
    {
        if (m_establish == nullptr)
            return -1;
        jint fd = env_->CallIntMethod(bridge_, m_establish);
        if (env_->ExceptionCheck())
        {
            env_->ExceptionDescribe();
            env_->ExceptionClear();
            return -1;
        }
        return fd;
    }

    bool tun_builder_persist() override
    {
        // Deliberately no TUN persistence: every reconnect creates a fresh
        // Android interface and the core closes the previous descriptor.
        return false;
    }

    std::vector<std::string> tun_builder_get_local_networks(bool) override
    {
        // LAN bypass is not supported; return no exclusions.
        return {};
    }

    void tun_builder_establish_lite() override
    {
        if (m_establish_lite != nullptr)
            env_->CallVoidMethod(bridge_, m_establish_lite);
    }

    void tun_builder_teardown(bool disconnect) override
    {
        if (m_teardown != nullptr)
            env_->CallVoidMethod(bridge_, m_teardown, boolToJni(disconnect));
    }

    bool socket_protect(openvpn_io::detail::socket_type socket, std::string remote, bool) override
    {
        if (m_protect == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, m_protect, static_cast<jint>(socket));
        const bool ok = checkedBoolean(result);
        if (debug_log_ && m_log != nullptr)
        {
            // Only the address family and port are reported; the literal address
            // is never logged.
            size_t colons = 0;
            for (const char ch : remote)
            {
                if (ch == ':')
                    ++colons;
            }
            const std::string family = colons >= 2 ? "ipv6" : "ipv4";
            const auto split = remote.rfind(':');
            const std::string port = split == std::string::npos ? std::string("?") : remote.substr(split + 1);
            emitLog("socket_protect family=" + family + " port=" + port + " ok=" + (ok ? "true" : "false"));
        }
        return ok;
    }

    void event(const Event& ev) override
    {
        if (m_event == nullptr)
            return;
        if (debug_log_)
            emitLog("event " + ev.name + (ev.info.empty() ? std::string() : " | " + redact(ev.info)));
        jstring name = env_->NewStringUTF(ev.name.c_str());
        jstring info = env_->NewStringUTF(ev.info.c_str());
        if (name == nullptr || info == nullptr)
        {
            deleteLocal(name);
            deleteLocal(info);
            return;
        }
        env_->CallVoidMethod(bridge_, m_event, name, info, boolToJni(ev.error), boolToJni(ev.fatal));
        deleteLocal(name);
        deleteLocal(info);
    }

    void log(const LogInfo& li) override
    {
        // Production builds discard core logs: they can contain profile and
        // connection detail. Debug builds forward a redacted copy so transport
        // problems can be diagnosed without exposing credentials or addresses.
        if (debug_log_ && m_log != nullptr && !li.text.empty())
            emitLog(redact(li.text));
    }

    void acc_event(const openvpn::ClientAPI::AppCustomControlMessageEvent&) override
    {
        // Application custom control messages are not used by this product.
    }

    void external_pki_cert_request(openvpn::ClientAPI::ExternalPKICertRequest&) override
    {
        // External PKI is not supported; shared profiles carry their own material.
    }

    void external_pki_sign_request(openvpn::ClientAPI::ExternalPKISignRequest&) override
    {
        // External PKI is not supported.
    }

    bool pause_on_connection_timeout() override
    {
        return false;
    }

  private:
    static jboolean boolToJni(bool value)
    {
        return value ? JNI_TRUE : JNI_FALSE;
    }

    void emitLog(const std::string& text)
    {
        if (m_log == nullptr || text.empty())
            return;
        jstring line = env_->NewStringUTF(text.c_str());
        if (line == nullptr)
        {
            env_->ExceptionClear();
            return;
        }
        env_->CallVoidMethod(bridge_, m_log, line);
        env_->DeleteLocalRef(line);
        if (env_->ExceptionCheck())
        {
            env_->ExceptionDescribe();
            env_->ExceptionClear();
        }
    }

    bool checkedBoolean(jboolean value)
    {
        if (env_->ExceptionCheck())
        {
            env_->ExceptionDescribe();
            env_->ExceptionClear();
            return false;
        }
        return value == JNI_TRUE;
    }

    bool callBool(jmethodID method)
    {
        if (method == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, method);
        return checkedBoolean(result);
    }

    bool callBoolInt(jmethodID method, int value)
    {
        if (method == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, method, static_cast<jint>(value));
        return checkedBoolean(result);
    }

    bool callBoolIntBool(jmethodID method, int first, bool second)
    {
        if (method == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, method, static_cast<jint>(first), boolToJni(second));
        return checkedBoolean(result);
    }

    bool callBoolTwoBoolInt(jmethodID method, bool first, bool second, jint third)
    {
        if (method == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, method, boolToJni(first), boolToJni(second), third);
        return checkedBoolean(result);
    }

    bool callBoolString(jmethodID method, const std::string& value)
    {
        if (method == nullptr)
            return false;
        jstring j_value = env_->NewStringUTF(value.c_str());
        if (j_value == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, method, j_value);
        deleteLocal(j_value);
        return checkedBoolean(result);
    }

    bool callBoolStringBool(jmethodID method, const std::string& value, bool flag)
    {
        if (method == nullptr)
            return false;
        jstring j_value = env_->NewStringUTF(value.c_str());
        if (j_value == nullptr)
            return false;
        jboolean result = env_->CallBooleanMethod(bridge_, method, j_value, boolToJni(flag));
        deleteLocal(j_value);
        return checkedBoolean(result);
    }

    jobjectArray stringsToArray(const std::vector<std::string>& values)
    {
        jclass string_class = env_->FindClass("java/lang/String");
        if (string_class == nullptr)
            return nullptr;
        jobjectArray array = env_->NewObjectArray(static_cast<jsize>(values.size()), string_class, nullptr);
        env_->DeleteLocalRef(string_class);
        if (array == nullptr)
            return nullptr;
        for (jsize i = 0; i < static_cast<jsize>(values.size()); ++i)
        {
            jstring item = env_->NewStringUTF(values[i].c_str());
            if (item == nullptr)
            {
                env_->DeleteLocalRef(array);
                return nullptr;
            }
            env_->SetObjectArrayElement(array, i, item);
            env_->DeleteLocalRef(item);
        }
        return array;
    }

    void deleteLocal(jobject object)
    {
        if (object != nullptr)
            env_->DeleteLocalRef(object);
    }

    JNIEnv* env_;
    jobject bridge_;
    bool debug_log_ = false;

    jmethodID m_new = nullptr;
    jmethodID m_set_layer = nullptr;
    jmethodID m_set_remote = nullptr;
    jmethodID m_add_address = nullptr;
    jmethodID m_route_metric = nullptr;
    jmethodID m_add_route = nullptr;
    jmethodID m_exclude_route = nullptr;
    jmethodID m_reroute_gw = nullptr;
    jmethodID m_dns = nullptr;
    jmethodID m_mtu = nullptr;
    jmethodID m_session = nullptr;
    jmethodID m_allow_family = nullptr;
    jmethodID m_allow_local_dns = nullptr;
    jmethodID m_establish = nullptr;
    jmethodID m_persist = nullptr;
    jmethodID m_local_networks = nullptr;
    jmethodID m_establish_lite = nullptr;
    jmethodID m_teardown = nullptr;
    jmethodID m_protect = nullptr;
    jmethodID m_event = nullptr;
    jmethodID m_log = nullptr;
};

struct EngineHandle
{
    JavaVM* vm = nullptr;
    jobject bridge = nullptr;
    std::string profile;
    // The client pointer is only valid for the duration of runConnect(). Every
    // reader takes client_mutex, and the worker clears the pointer under the
    // same mutex before the object is destroyed, so stop()/reconnect() can
    // never touch a dead object.
    std::mutex client_mutex;
    AndroidOpenVpnClient* client = nullptr;
    std::thread worker;
    std::atomic<bool> started{false};
    std::atomic<bool> cancel_requested{false};
    bool debug_log = false;
};

std::mutex g_registry_mutex;
std::unordered_map<jlong, std::shared_ptr<EngineHandle>> g_registry;
jlong g_next_handle = 1;

std::shared_ptr<EngineHandle> findHandle(jlong id)
{
    std::lock_guard<std::mutex> lock(g_registry_mutex);
    const auto it = g_registry.find(id);
    return it == g_registry.end() ? nullptr : it->second;
}

std::shared_ptr<EngineHandle> takeHandle(jlong id)
{
    std::lock_guard<std::mutex> lock(g_registry_mutex);
    const auto it = g_registry.find(id);
    if (it == g_registry.end())
        return nullptr;
    auto handle = it->second;
    g_registry.erase(it);
    return handle;
}

void sendEvent(JNIEnv* env, jobject bridge, const char* name, const char* info, bool error, bool fatal)
{
    jclass cls = env->GetObjectClass(bridge);
    if (cls == nullptr)
        return;
    jmethodID method = env->GetMethodID(cls, "onNativeEvent", "(Ljava/lang/String;Ljava/lang/String;ZZ)V");
    env->DeleteLocalRef(cls);
    if (method == nullptr)
    {
        env->ExceptionClear();
        return;
    }
    jstring j_name = env->NewStringUTF(name);
    jstring j_info = env->NewStringUTF(info);
    if (j_name != nullptr && j_info != nullptr)
    {
        env->CallVoidMethod(bridge, method, j_name, j_info,
                            error ? JNI_TRUE : JNI_FALSE,
                            fatal ? JNI_TRUE : JNI_FALSE);
        if (env->ExceptionCheck())
        {
            env->ExceptionDescribe();
            env->ExceptionClear();
        }
    }
    if (j_name != nullptr)
        env->DeleteLocalRef(j_name);
    if (j_info != nullptr)
        env->DeleteLocalRef(j_info);
}

void runConnect(std::shared_ptr<EngineHandle> handle)
{
    JNIEnv* env = nullptr;
    bool attached = false;
    if (handle->vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK)
    {
        if (handle->vm->AttachCurrentThread(&env, nullptr) != JNI_OK)
            return;
        attached = true;
    }

    if (handle->debug_log)
    {
        // Debug builds only: keep the core's default INFO verbosity. Raising it
        // to TRACE floods logcat with per-packet lines during reliability tests
        // and can rotate away the app's own lifecycle evidence.
        openvpn::ProtoContext::set_log_level(openvpn::logging::LOG_LEVEL_INFO);
    }

    {
        AndroidOpenVpnClient client(env, handle->bridge, handle->debug_log);
        {
            std::lock_guard<std::mutex> lock(handle->client_mutex);
            handle->client = &client;
        }

        openvpn::ClientAPI::Config config;
        config.content = std::move(handle->profile);
        handle->profile.clear();

        if (handle->cancel_requested.load())
        {
            sendEvent(env, handle->bridge, "DISCONNECTED", "", false, false);
        }
        else
        {
            const auto eval = client.eval_config(config);
            if (eval.error)
            {
                sendEvent(env, handle->bridge, "CONFIG_ERROR", "configuration rejected", true, true);
            }
            else if (handle->cancel_requested.load())
            {
                sendEvent(env, handle->bridge, "DISCONNECTED", "", false, false);
            }
            else
            {
                const auto status = client.connect();
                if (status.error)
                    sendEvent(env, handle->bridge, "CONNECT_ERROR", "connection failed", true, true);
            }
        }

        {
            std::lock_guard<std::mutex> lock(handle->client_mutex);
            handle->client = nullptr;
        }
    }

    if (env->ExceptionCheck())
    {
        env->ExceptionDescribe();
        env->ExceptionClear();
    }

    sendEvent(env, handle->bridge, "DISCONNECTED", "", false, false);

    if (attached)
        handle->vm->DetachCurrentThread();
}

jlong nativeCreate(JNIEnv* env, jobject, jobject bridge, jbyteArray profile, jboolean debug_log)
{
    if (bridge == nullptr || profile == nullptr)
        return kInvalidHandle;

    const jsize length = env->GetArrayLength(profile);
    if (length <= 0 || static_cast<size_t>(length) > kMaxProfileBytes)
        return kInvalidHandle;

    std::string content(static_cast<size_t>(length), '\0');
    env->GetByteArrayRegion(profile, 0, length, reinterpret_cast<jbyte*>(content.data()));
    if (env->ExceptionCheck())
    {
        env->ExceptionDescribe();
        env->ExceptionClear();
        return kInvalidHandle;
    }

    jobject bridge_ref = env->NewGlobalRef(bridge);
    if (bridge_ref == nullptr)
        return kInvalidHandle;

    auto handle = std::make_shared<EngineHandle>();
    handle->vm = nullptr;
    if (env->GetJavaVM(&handle->vm) != JNI_OK)
    {
        env->DeleteGlobalRef(bridge_ref);
        return kInvalidHandle;
    }
    handle->bridge = bridge_ref;
    handle->profile = std::move(content);
    handle->debug_log = debug_log == JNI_TRUE;

    std::lock_guard<std::mutex> lock(g_registry_mutex);
    const jlong id = g_next_handle++;
    g_registry.emplace(id, handle);
    return id;
}

jint nativeStart(JNIEnv*, jobject, jlong id)
{
    auto handle = findHandle(id);
    if (handle == nullptr)
        return -1;
    if (handle->started.exchange(true))
        return -2;
    try
    {
        handle->worker = std::thread(runConnect, handle);
    }
    catch (...)
    {
        handle->started.store(false);
        return -3;
    }
    return 0;
}

void nativeStop(JNIEnv*, jobject, jlong id)
{
    auto handle = findHandle(id);
    if (handle == nullptr)
        return;
    std::lock_guard<std::mutex> lock(handle->client_mutex);
    if (handle->client != nullptr)
        handle->client->stop();
}

jint nativeReconnect(JNIEnv*, jobject, jlong id, jint seconds)
{
    auto handle = findHandle(id);
    if (handle == nullptr)
        return -1;
    std::lock_guard<std::mutex> lock(handle->client_mutex);
    if (handle->client == nullptr)
        return -2;
    try
    {
        handle->client->reconnect(seconds < 0 ? 0 : static_cast<int>(seconds));
    }
    catch (...)
    {
        return -3;
    }
    return 0;
}

void nativeDestroy(JNIEnv* env, jobject, jlong id)
{
    auto handle = takeHandle(id);
    if (handle == nullptr)
        return;

    // Ask the worker to abort before it enters connect(), then wait briefly for
    // the client object to exist so stop() can interrupt an in-flight session.
    handle->cancel_requested.store(true);
    for (int i = 0; i < 200; ++i)
    {
        {
            std::lock_guard<std::mutex> lock(handle->client_mutex);
            if (handle->client != nullptr)
            {
                handle->client->stop();
                break;
            }
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }

    if (handle->worker.joinable())
        handle->worker.join();

    if (handle->bridge != nullptr)
        env->DeleteGlobalRef(handle->bridge);
    handle->bridge = nullptr;
}

jstring nativeVersion(JNIEnv* env, jobject)
{
    return env->NewStringUTF(OPENVPN_VERSION);
}

const JNINativeMethod kMethods[] = {
    {"nativeCreate", "(Ljava/lang/Object;[BZ)J", reinterpret_cast<void*>(nativeCreate)},
    {"nativeStart", "(J)I", reinterpret_cast<void*>(nativeStart)},
    {"nativeStop", "(J)V", reinterpret_cast<void*>(nativeStop)},
    {"nativeReconnect", "(JI)I", reinterpret_cast<void*>(nativeReconnect)},
    {"nativeDestroy", "(J)V", reinterpret_cast<void*>(nativeDestroy)},
    {"nativeVersion", "()Ljava/lang/String;", reinterpret_cast<void*>(nativeVersion)},
};

} // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*)
{
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK)
        return JNI_ERR;

    jclass cls = env->FindClass("com/tahmidx/vpn/vpn/OpenVpn3Native");
    if (cls == nullptr)
    {
        // Fall back to name-mangled exports below; the library can still load.
        env->ExceptionClear();
        return JNI_VERSION_1_6;
    }

    if (env->RegisterNatives(cls, kMethods, sizeof(kMethods) / sizeof(kMethods[0])) != JNI_OK)
        env->ExceptionClear();
    env->DeleteLocalRef(cls);
    return JNI_VERSION_1_6;
}

// Fallback name-mangled entry points in case RegisterNatives is unavailable.
// The Kotlin package is fixed even when the application ID changes.
extern "C" JNIEXPORT jlong JNICALL
Java_com_tahmidx_vpn_vpn_OpenVpn3Native_nativeCreate(JNIEnv* env, jobject thiz, jobject bridge, jbyteArray profile, jboolean debug_log)
{
    return nativeCreate(env, thiz, bridge, profile, debug_log);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_tahmidx_vpn_vpn_OpenVpn3Native_nativeStart(JNIEnv* env, jobject thiz, jlong id)
{
    return nativeStart(env, thiz, id);
}

extern "C" JNIEXPORT void JNICALL
Java_com_tahmidx_vpn_vpn_OpenVpn3Native_nativeStop(JNIEnv* env, jobject thiz, jlong id)
{
    nativeStop(env, thiz, id);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_tahmidx_vpn_vpn_OpenVpn3Native_nativeReconnect(JNIEnv* env, jobject thiz, jlong id, jint seconds)
{
    return nativeReconnect(env, thiz, id, seconds);
}

extern "C" JNIEXPORT void JNICALL
Java_com_tahmidx_vpn_vpn_OpenVpn3Native_nativeDestroy(JNIEnv* env, jobject thiz, jlong id)
{
    nativeDestroy(env, thiz, id);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_tahmidx_vpn_vpn_OpenVpn3Native_nativeVersion(JNIEnv* env, jobject thiz)
{
    return nativeVersion(env, thiz);
}

extern "C" JNIEXPORT void JNICALL JNI_OnUnload(JavaVM*, void*)
{
    std::lock_guard<std::mutex> lock(g_registry_mutex);
    g_registry.clear();
}
