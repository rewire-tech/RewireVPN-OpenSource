package com.tahmidx.vpn.ui.privacy

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.privacy.InstalledApp
import com.tahmidx.vpn.privacy.InstalledApps
import com.tahmidx.vpn.privacy.KillSwitch
import com.tahmidx.vpn.privacy.KillSwitchStatus
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.privacy.PrivacyPreferencesStore
import com.tahmidx.vpn.privacy.SplitMode
import com.tahmidx.vpn.vpn.TahmidxVpnService
import com.tahmidx.vpn.vpn.VpnConnectionManager
import com.tahmidx.vpn.vpn.VpnConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Owns the persisted privacy policy, installed-app list and system kill-switch state. */
class PrivacyViewModel(application: Application) : AndroidViewModel(application) {
    private val store = PrivacyPreferencesStore(application)

    val preferences: StateFlow<PrivacyPreferences> = store.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PrivacyPreferences(),
    )

    /** Bumped whenever the screen resumes so a fresh system read is performed. */
    private val refreshTick = MutableStateFlow(0)

    val killSwitch: StateFlow<KillSwitchStatus> = combine(
        VpnConnectionManager.systemVpnState,
        refreshTick,
    ) { system, _ ->
        KillSwitch.detect(getApplication(), system)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KillSwitch.detect(application),
    )

    private val mutableApps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = mutableApps.asStateFlow()

    fun refreshKillSwitch() {
        refreshTick.value += 1
        // Ask the running session to re-read the real Always-on/lockdown flags;
        // Secure settings are not readable by apps on every OEM build.
        val state = VpnConnectionManager.state.value
        val sessionActive = state !is VpnConnectionState.Idle && state !is VpnConnectionState.Disconnected
        if (sessionActive) {
            runCatching {
                getApplication<Application>().startService(
                    Intent(getApplication(), TahmidxVpnService::class.java)
                        .setAction(TahmidxVpnService.ACTION_SYNC_STATE),
                )
            }
        }
    }

    fun loadApps() {
        if (mutableApps.value != null) return
        viewModelScope.launch { mutableApps.value = InstalledApps.load(getApplication()) }
    }

    fun setAdBlocking(enabled: Boolean) = viewModelScope.launch { store.setAdBlocking(enabled) }

    fun useAdGuardDns() = viewModelScope.launch {
        store.setDnsProvider("adguard")
        store.setAdBlocking(true)
    }

    fun setAutomaticDns() = viewModelScope.launch { store.setAutomaticDns() }

    fun setDnsProvider(id: String) = viewModelScope.launch { store.setDnsProvider(id) }

    fun setCustomDns(servers: List<String>) = viewModelScope.launch { store.setCustomDns(servers) }

    fun setSplitMode(mode: SplitMode) = viewModelScope.launch { store.setSplitMode(mode) }

    fun setSplitPackages(packages: Set<String>) = viewModelScope.launch { store.setSplitPackages(packages) }
}
