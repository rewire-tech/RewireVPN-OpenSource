package com.tahmidx.vpn.debug

import android.content.Intent
import android.net.TrafficStats
import android.net.VpnService
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.tahmidx.vpn.vpn.TahmidxVpnService
import com.tahmidx.vpn.vpn.VpnConnectionManager
import com.tahmidx.vpn.vpn.VpnConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.RandomAccessFile

/**
 * Debug-only local profile test harness.
 *
 * Reads a shared OpenVPN profile from app-private storage
 * (`filesDir/tahmidx_test.ovpn`), overwrites and deletes that file, then runs
 * the normal VPN permission + foreground-service flow. The profile is kept only
 * in memory and is never logged, placed in an Intent, or written to shared
 * storage. This activity is absent from release builds.
 */
class LocalProfileTestActivity : ComponentActivity() {
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        statusView = TextView(this).apply {
            textSize = 16f
            text = "Waiting for test profile…"
        }
        val connectButton = Button(this).apply {
            text = "Connect with local test profile"
            setOnClickListener { beginConnection() }
        }
        val disconnectButton = Button(this).apply {
            text = "Disconnect"
            setOnClickListener {
                startService(
                    Intent(this@LocalProfileTestActivity, TahmidxVpnService::class.java)
                        .setAction(TahmidxVpnService.ACTION_DISCONNECT),
                )
            }
        }
        layout.addView(statusView)
        layout.addView(connectButton)
        layout.addView(disconnectButton)
        setContentView(layout)

        lifecycleScope.launch {
            VpnConnectionManager.state.collect { state ->
                statusView.text = stateText(state)
                Log.i(TAG, "state=${state::class.simpleName}")
            }
        }

        if (!profileExists()) {
            statusView.text = "No test profile in app-private storage; place files/tahmidx_test.ovpn then tap Connect."
        }
    }

    private fun profileExists(): Boolean = File(filesDir, PROFILE_NAME).isFile

    private fun beginConnection() {
        val profile = readAndWipeProfile()
        if (profile == null) {
            statusView.text = "No readable test profile in app-private storage."
            return
        }

        Log.i(TAG, "uid traffic before connect: ${trafficSnapshot()}")
        lifecycleScope.launch {
            delay(6_000)
            Log.i(TAG, "uid traffic after 6s: ${trafficSnapshot()}")
        }

        VpnConnectionManager.setPendingProfile(profile)
        val consent = VpnService.prepare(this)
        if (consent == null) {
            startVpnService()
        } else {
            startActivityForResult(consent, REQUEST_VPN_CONSENT)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VPN_CONSENT) {
            if (resultCode == RESULT_OK) {
                startVpnService()
            } else {
                VpnConnectionManager.clearPendingProfile()
                VpnConnectionManager.reportError("VPN permission was denied.")
            }
        }
    }

    private fun startVpnService() {
        ContextCompat.startForegroundService(
            this,
            Intent(this, TahmidxVpnService::class.java).setAction(TahmidxVpnService.ACTION_CONNECT),
        )
    }

    private fun readAndWipeProfile(): CharArray? {
        val file = File(filesDir, PROFILE_NAME)
        if (!file.isFile) return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        runCatching {
            RandomAccessFile(file, "rw").use { raf ->
                val zeros = ByteArray(raf.length().toInt().coerceAtLeast(0))
                raf.seek(0)
                raf.write(zeros)
                raf.setLength(0)
            }
        }
        file.delete()
        if (text.isBlank() || text.length > 1_000_000) return null
        return text.toCharArray()
    }

    private fun trafficSnapshot(): String {
        val uid = Process.myUid()
        return "tx=${TrafficStats.getUidTxBytes(uid)} rx=${TrafficStats.getUidRxBytes(uid)}"
    }

    private fun stateText(state: VpnConnectionState): String = when (state) {
        is VpnConnectionState.Idle -> "Idle"
        is VpnConnectionState.Preparing -> "Preparing…"
        is VpnConnectionState.Connecting -> "Connecting…"
        is VpnConnectionState.Reconnecting -> "Reconnecting… (attempt ${state.attempt})"
        is VpnConnectionState.Connected -> "CONNECTED (native engine)"
        is VpnConnectionState.Disconnecting -> "Disconnecting…"
        is VpnConnectionState.Disconnected -> "Disconnected"
        is VpnConnectionState.Error -> "Error: ${state.message}"
    }

    private companion object {
        const val TAG = "TahmidxVpnTest"
        const val PROFILE_NAME = "tahmidx_test.ovpn"
        const val REQUEST_VPN_CONSENT = 4301
    }
}
