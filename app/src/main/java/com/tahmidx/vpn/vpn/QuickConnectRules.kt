package com.tahmidx.vpn.vpn

/**
 * Pure eligibility rules for the Quick Settings silent-connect path.
 *
 * The tile may start the tunnel without opening the app only when Android VPN
 * consent exists and the active
 * server selection mode has a valid target (Automatic always does; Manual
 * requires a remembered manual server). Anything else opens the app instead.
 */
internal object QuickConnectRules {
    fun canConnectSilently(
        consentGranted: Boolean,
        selectionReady: Boolean,
    ): Boolean = consentGranted && selectionReady
}
