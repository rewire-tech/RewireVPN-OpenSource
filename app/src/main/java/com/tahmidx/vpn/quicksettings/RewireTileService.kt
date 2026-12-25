package com.tahmidx.vpn.quicksettings

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.tahmidx.vpn.MainActivity
import com.tahmidx.vpn.R
import com.tahmidx.vpn.vpn.QuickConnect
import com.tahmidx.vpn.vpn.TahmidxVpnService
import com.tahmidx.vpn.vpn.VpnConnectionManager
import com.tahmidx.vpn.vpn.VpnConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings entry point for Rewire VPN.
 *
 * It only starts the existing foreground service or opens the app. It never
 * bypasses Android VPN consent: that flow remains in MainActivity.
 */
class RewireTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        stateJob?.cancel()
        stateJob = scope.launch {
            VpnConnectionManager.state.collect { render(it) }
        }
    }

    override fun onStopListening() {
        stateJob?.cancel()
        stateJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        when (VpnConnectionManager.state.value) {
            is VpnConnectionState.Connected -> requestDisconnect()
            is VpnConnectionState.Connecting -> requestDisconnect()
            is VpnConnectionState.Reconnecting -> requestDisconnect()
            is VpnConnectionState.Preparing -> requestDisconnect()
            is VpnConnectionState.Disconnecting -> Unit
            else -> scope.launch { connectSilentlyOrOpenApp() }
        }
    }

    /**
     * Returning users connect without leaving the shade. The offline checks are
     * instant; the foreground service re-validates consent and the local profile
     * selection before it touches the tunnel. Anything that genuinely needs the
     * user (consent or missing profile) opens the app instead.
     */
    private suspend fun connectSilentlyOrOpenApp() {
        val silent = runCatching { QuickConnect.canConnectSilently(applicationContext) }
            .getOrDefault(false)
        if (silent) {
            runCatching {
                ContextCompat.startForegroundService(
                    this@RewireTileService,
                    Intent(this@RewireTileService, TahmidxVpnService::class.java)
                        .setAction(TahmidxVpnService.ACTION_QUICK_CONNECT),
                )
            }.onFailure { openApp(connectLast = true) }
        } else {
            openApp(connectLast = true)
        }
    }

    override fun onDestroy() {
        stateJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun render(state: VpnConnectionState) {
        val tile = qsTile ?: return
        tile.state = if (QuickTileState.isActive(state)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = QuickTileState.subtitle(state)
        }
        tile.updateTile()
    }

    private fun requestDisconnect() {
        startService(
            Intent(this, TahmidxVpnService::class.java)
                .setAction(TahmidxVpnService.ACTION_DISCONNECT),
        )
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp(connectLast: Boolean) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(
                MainActivity.EXTRA_QUICK_ACTION,
                if (connectLast) {
                    MainActivity.ACTION_CONNECT_LAST
                } else {
                    MainActivity.ACTION_OPEN_LOCATIONS
                },
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
