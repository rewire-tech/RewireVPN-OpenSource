package com.tahmidx.vpn.debug

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import com.tahmidx.vpn.nativebridge.NativeSmokeBridge
import com.tahmidx.vpn.nativebridge.OpenVpn3Diagnostics
import com.tahmidx.vpn.vpn.OpenVpn3Native

/**
 * Debug-only diagnostic harness.
 *
 * Step 26B-2A verified the isolated JNI smoke library. Step 26B-3B-3 extends the
 * harness to the OpenVPN 3 Core diagnostic library: it reports the native version
 * and parses a synthetic, non-secret profile offline.
 *
 * It performs no VPN action: no connect, no VpnService, no TUN, no routing, DNS
 * or socket protection. The synthetic profile contains no credentials, real
 * server address, certificates or keys.
 *
 * Launch explicitly with:
 * `adb shell am start -n com.tahmidx.vpn/com.tahmidx.vpn.debug.NativeSmokeActivity`
 */
class NativeSmokeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val smoke = runCatching { NativeSmokeBridge.describe() }
            .getOrElse { "ERROR:${it.javaClass.simpleName}" }

        val openVpnAvailable = OpenVpn3Diagnostics.isAvailable()
        val openVpnVersion = OpenVpn3Diagnostics.version()
        val evalResult = OpenVpn3Diagnostics.evalConfig(SYNTHETIC_PROFILE)
        val engineVersion = runCatching { OpenVpn3Native.nativeVersion() }
            .getOrElse { "unavailable" }

        Log.i(SMOKE_TAG, "describe=$smoke")
        Log.i(OPENVPN_TAG, "available=$openVpnAvailable")
        Log.i(OPENVPN_TAG, "version=$openVpnVersion")
        Log.i(OPENVPN_TAG, "eval=$evalResult")
        Log.i(OPENVPN_TAG, "engine_version=$engineVersion")

        val report = buildString {
            appendLine("smoke: $smoke")
            appendLine()
            appendLine("openvpn available: $openVpnAvailable")
            appendLine("openvpn version: $openVpnVersion")
            appendLine("eval_config: $evalResult")
            appendLine("engine version: $engineVersion")
        }

        setContentView(TextView(this).apply {
            text = report
            textSize = 16f
            setPadding(48, 96, 48, 48)
        })
    }

    private companion object {
        const val SMOKE_TAG = "TahmidxJniSmoke"
        const val OPENVPN_TAG = "TahmidxOpenVpn3"

        /**
         * Synthetic, non-secret profile. `example.invalid` is a reserved domain,
         * and no credentials, certificates or keys are present. It exists only to
         * exercise the offline option parser.
         */
        val SYNTHETIC_PROFILE = """
            client
            dev tun
            proto udp
            remote example.invalid 1194
            remote-cert-tls server
            nobind
            auth-nocache
        """.trimIndent()
    }
}
