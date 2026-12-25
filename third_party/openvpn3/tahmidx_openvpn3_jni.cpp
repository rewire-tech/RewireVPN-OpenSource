// Step 26B-3B-2 diagnostic JNI surface for the isolated OpenVPN 3 Core build.
//
// This file deliberately exposes only offline diagnostics:
//   - nativeVersion():     OpenVPN Core, mbed TLS and ABI build string.
//   - nativeEvalConfig():  parses a caller-supplied profile with
//                          OpenVPNClientHelper::eval_config() and returns a
//                          coarse status. It never calls connect(), never
//                          establishes a TUN interface, never requests VPN
//                          permissions or sockets, and never persists or logs
//                          the profile.
//
// The library is built standalone and is not loaded by the Android app yet.

#include <jni.h>

#include <string>

#include <mbedtls/version.h>

#include <client/ovpncli.hpp>
#include <openvpn/common/version.hpp>

namespace {

std::string mbedtlsVersion()
{
    char buffer[32] = {0};
    mbedtls_version_get_string_full(buffer);
    return std::string(buffer);
}

} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_tahmidx_vpn_nativebridge_OpenVpn3Diagnostics_nativeVersion(
        JNIEnv* env,
        jobject /* thiz */)
{
    const std::string text = std::string("openvpn=") + OPENVPN_VERSION
        + " mbedtls=" + mbedtlsVersion()
        + " abi=arm64-v8a";
    return env->NewStringUTF(text.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_tahmidx_vpn_nativebridge_OpenVpn3Diagnostics_nativeEvalConfig(
        JNIEnv* env,
        jobject /* thiz */,
        jstring profile)
{
    if (profile == nullptr)
    {
        return env->NewStringUTF("status=error reason=missing-profile");
    }

    const char* utf = env->GetStringUTFChars(profile, nullptr);
    if (utf == nullptr)
    {
        return env->NewStringUTF("status=error reason=jni-string");
    }

    // Copy into a local buffer and release the JNI reference immediately.
    std::string content(utf);
    env->ReleaseStringUTFChars(profile, utf);

    try
    {
        openvpn::ClientAPI::OpenVPNClientHelper helper;
        openvpn::ClientAPI::Config config;
        config.content = std::move(content);

        // Offline option evaluation only. No credentials, no network, no TUN.
        const openvpn::ClientAPI::EvalConfig eval = helper.eval_config(config);
        if (eval.error)
        {
            // Do not echo eval.message: it may contain profile-derived text.
            return env->NewStringUTF("status=error reason=eval-config");
        }

        std::string result = "status=ok";
        result += " autologin=";
        result += eval.autologin ? "true" : "false";
        result += " externalPki=";
        result += eval.externalPki ? "true" : "false";
        return env->NewStringUTF(result.c_str());
    }
    catch (...)
    {
        return env->NewStringUTF("status=error reason=exception");
    }
}
