package com.tahmidx.vpn.quicksettings

import com.tahmidx.vpn.vpn.VpnConnectionState

/** Pure mapping from the VPN state to Quick Settings presentation. */
internal object QuickTileState {
    fun isActive(state: VpnConnectionState): Boolean = when (state) {
        is VpnConnectionState.Connected -> true
        is VpnConnectionState.Connecting -> true
        is VpnConnectionState.Reconnecting -> true
        is VpnConnectionState.Preparing -> true
        else -> false
    }

    fun subtitle(state: VpnConnectionState): String = when (state) {
        is VpnConnectionState.Connected -> "Connected"
        is VpnConnectionState.Connecting -> "Connecting…"
        is VpnConnectionState.Reconnecting -> "Reconnecting…"
        is VpnConnectionState.Preparing -> "Preparing…"
        is VpnConnectionState.Disconnecting -> "Disconnecting…"
        is VpnConnectionState.Error -> "Tap to retry"
        else -> "Tap to connect"
    }
}
