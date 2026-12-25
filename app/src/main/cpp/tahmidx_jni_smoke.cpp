// Step 26B-1 JNI smoke test only.
//
// Deliberately isolated from OpenVPN, VpnService, profiles, and the network.
// It exposes a single constant string so the build can prove that a native
// library compiles, links, loads on demand, and reports the ABI it was built for.

#include <jni.h>

#if defined(__aarch64__)
#define TAHMIDX_SMOKE_ABI "arm64-v8a"
#elif defined(__x86_64__)
#define TAHMIDX_SMOKE_ABI "x86_64"
#elif defined(__arm__)
#define TAHMIDX_SMOKE_ABI "armeabi-v7a"
#elif defined(__i386__)
#define TAHMIDX_SMOKE_ABI "x86"
#else
#define TAHMIDX_SMOKE_ABI "unknown"
#endif

namespace {

constexpr const char* kDescription = "tahmidx-native-smoke/1.0.0 (" TAHMIDX_SMOKE_ABI ")";

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_tahmidx_vpn_nativebridge_NativeSmokeBridge_nativeDescribe(
        JNIEnv* env,
        jobject /* thiz */) {
    return env->NewStringUTF(kDescription);
}
