package com.tahmidx.vpn.nativebridge

import android.os.Build
import android.util.Log

/**
 * Step 26B-3B-3 debug-only bridge to the isolated OpenVPN 3 Core diagnostic
 * library.
 *
 * Guarantees:
 * - The native library is loaded only when this object is first used, never at
 *   app startup.
 * - Loading is skipped entirely on non-`arm64-v8a` devices, because the
 *   diagnostic library is built for `arm64-v8a` only.
 * - No connect, VpnService, TUN, routing, DNS or socket-protection call exists
 *   here. The only native entry points are version reporting and offline
 *   configuration parsing.
 * - Profile text passed to [evalConfig] is never logged or persisted.
 */
object OpenVpn3Diagnostics {
    private const val LIBRARY_NAME = "tahmidx_openvpn3"
    private const val LOG_TAG = "TahmidxOpenVpn3"

    private val isArm64Device: Boolean = Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }

    private val loadFailure: Throwable? = if (isArm64Device) {
        runCatching { System.loadLibrary(LIBRARY_NAME) }.exceptionOrNull()
    } else {
        UnsupportedOperationException("diagnostic library is arm64-v8a only")
    }

    fun isAvailable(): Boolean {
        val failure = loadFailure
        if (failure != null) {
            Log.w(LOG_TAG, "unavailable: ${failure.javaClass.simpleName}")
        }
        return failure == null
    }

    /** Returns the native build string, or `unavailable=<reason>` on failure. */
    fun version(): String {
        if (loadFailure != null) {
            return "unavailable=${loadFailure.javaClass.simpleName}"
        }
        return runCatching { nativeVersion() }
            .getOrElse { "unavailable=${it.javaClass.simpleName}" }
    }

    /**
     * Parses a caller-supplied profile offline. Returns coarse status flags only;
     * profile content is never echoed back.
     */
    fun evalConfig(profile: String): String {
        if (loadFailure != null) {
            return "status=error reason=unavailable"
        }
        return runCatching { nativeEvalConfig(profile) }
            .getOrElse { "status=error reason=jni" }
    }

    private external fun nativeVersion(): String
    private external fun nativeEvalConfig(profile: String): String
}
