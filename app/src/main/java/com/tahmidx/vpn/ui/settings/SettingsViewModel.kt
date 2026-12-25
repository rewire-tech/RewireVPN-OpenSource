package com.tahmidx.vpn.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.ui.theme.TahmidxVisualPreferences
import com.tahmidx.vpn.ui.theme.ThemeMode
import com.tahmidx.vpn.ui.theme.VisualPreferencesStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Holds the persisted visual preferences used by the whole UI. */
class SettingsViewModel(private val store: VisualPreferencesStore) : ViewModel() {
    val state: StateFlow<TahmidxVisualPreferences> = store.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TahmidxVisualPreferences(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { store.setThemeMode(mode) }
    }

    fun setReduceMotion(enabled: Boolean) {
        viewModelScope.launch { store.setReduceMotion(enabled) }
    }

    companion object {
        fun factory(store: VisualPreferencesStore) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(store) as T
        }
    }
}
