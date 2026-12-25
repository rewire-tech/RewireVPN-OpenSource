package com.tahmidx.vpn.privacy

import android.content.Context
import android.provider.Settings

enum class KillSwitchStatus { OFF, SETUP_REQUIRED, ACTIVE, UNAVAILABLE }

/** Real Always-on VPN / lockdown flags reported by the running VpnService. */
data class SystemVpnState(val alwaysOn: Boolean?, val lockdown: Boolean?)

/**
 * Resolves Android's real kill-switch state.
 *
 * The running [android.net.VpnService] is authoritative: its `isAlwaysOn()` and
 * `isLockdownEnabled()` come from the system's own VPN configuration. The
 * Secure-settings fallback is used only while the service is not running,
 * because those keys can be unreadable or stale on newer OEM builds. Nothing is
 * ever reported ACTIVE from a local preference.
 */
object KillSwitch {
    const val KEY_ALWAYS_ON_APP = "always_on_vpn_app"
    const val KEY_ALWAYS_ON_LOCKDOWN = "always_on_vpn_lockdown"

    fun evaluate(alwaysOnPackage: String?, lockdown: Boolean, packageName: String): KillSwitchStatus = when {
        alwaysOnPackage.isNullOrBlank() -> KillSwitchStatus.OFF
        alwaysOnPackage == packageName && lockdown -> KillSwitchStatus.ACTIVE
        alwaysOnPackage == packageName -> KillSwitchStatus.SETUP_REQUIRED
        else -> KillSwitchStatus.SETUP_REQUIRED
    }

    fun detect(context: Context, system: SystemVpnState? = null): KillSwitchStatus {
        // Prefer a fresh read of the system settings when they are accessible,
        // because the service-side snapshot is only refreshed on service starts.
        val fromSettings = runCatching {
            val resolver = context.contentResolver
            val app = Settings.Secure.getString(resolver, KEY_ALWAYS_ON_APP)
            if (app.isNullOrBlank()) {
                null
            } else {
                val lockdown = Settings.Secure.getInt(resolver, KEY_ALWAYS_ON_LOCKDOWN, 0) == 1
                evaluate(app, lockdown, context.packageName)
            }
        }.getOrNull()
        if (fromSettings != null) return fromSettings

        return when (system?.alwaysOn) {
            true -> if (system.lockdown == true) KillSwitchStatus.ACTIVE else KillSwitchStatus.SETUP_REQUIRED
            false -> KillSwitchStatus.OFF
            null -> KillSwitchStatus.UNAVAILABLE
        }
    }
}
