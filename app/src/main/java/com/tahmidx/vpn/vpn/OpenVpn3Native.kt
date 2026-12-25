package com.tahmidx.vpn.vpn

/**
 * Production native entry points for the OpenVPN 3 Core engine.
 *
 * The library is built for arm64-v8a only. Calling code must check the device
 * ABI and handle [UnsatisfiedLinkError] before creating a handle.
 */
internal object OpenVpn3Native {
    init {
        System.loadLibrary("tahmidx_vpn_engine")
    }

    external fun nativeCreate(bridge: Any, profile: ByteArray, debugLog: Boolean): Long

    external fun nativeStart(handle: Long): Int

    external fun nativeStop(handle: Long)

    external fun nativeReconnect(handle: Long, seconds: Int): Int

    external fun nativeDestroy(handle: Long)

    external fun nativeVersion(): String
}
