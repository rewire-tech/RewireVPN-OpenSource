package com.tahmidx.vpn.vpn

import com.tahmidx.vpn.privacy.PrivacyPolicy
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.privacy.SplitMode

/**
 * Tunnel policy applied while the OpenVPN engine builds the TUN interface.
 *
 * The service writes this immediately before a connection attempt, so the
 * native bridge sees a consistent DNS and per-app routing decision even when it
 * runs on the OpenVPN worker thread.
 */
object TunnelPolicy {
    @Volatile
    var dnsServers: List<String> = emptyList()
        private set

    @Volatile
    var splitMode: SplitMode = SplitMode.ALL
        private set

    @Volatile
    var splitPackages: Set<String> = emptySet()
        private set

    fun apply(preferences: PrivacyPreferences) {
        dnsServers = PrivacyPolicy.resolveDns(preferences).servers
        splitMode = preferences.effectiveSplitMode
        splitPackages = preferences.splitPackages
    }

    fun clear() {
        dnsServers = emptyList()
        splitMode = SplitMode.ALL
        splitPackages = emptySet()
    }
}
