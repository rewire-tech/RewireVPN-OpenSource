package com.tahmidx.vpn.nativebridge

/**
 * Step 26B-1 JNI smoke-test wrapper.
 *
 * The library is loaded only when [describe] is explicitly invoked. Nothing
 * here is wired to `VpnEngine`, `VpnService`, profile preparation, or the UI,
 * and it must not be used to represent a VPN connection.
 */
object NativeSmokeBridge {
    private const val LIBRARY_NAME = "tahmidx_jni_smoke"

    /**
     * Loads the smoke-test library on demand and returns its constant build
     * description, which includes the ABI the native code was compiled for.
     */
    fun describe(): String {
        System.loadLibrary(LIBRARY_NAME)
        return nativeDescribe()
    }

    private external fun nativeDescribe(): String
}
