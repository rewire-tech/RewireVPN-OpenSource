package com.tahmidx.vpn.ui.theme

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.visualPreferencesContext by preferencesDataStore("tahmidx_visual_preferences")

/**
 * Resolves the persisted appearance.
 *
 * 0.6.0 stores an explicit `theme_mode`. Installations upgraded from 0.5.0 only
 * have the old `dark_theme` boolean: a value there means the user made a choice,
 * while an absent value means they never did, so they now follow the system.
 */
fun resolveThemeMode(storedMode: String?, legacyDark: Boolean?): ThemeMode {
    storedMode?.let { raw ->
        ThemeMode.entries.firstOrNull { it.name == raw }?.let { return it }
    }
    return legacyDark?.let { if (it) ThemeMode.DARK else ThemeMode.LIGHT } ?: ThemeMode.SYSTEM
}

/** Persists local visual preferences so they survive process death and restarts. */
interface VisualPreferencesStore {
    val preferences: Flow<TahmidxVisualPreferences>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setReduceMotion(enabled: Boolean)
}

class DataStoreVisualPreferencesStore(context: Context) : VisualPreferencesStore {
    private val dataStore = context.applicationContext.visualPreferencesContext

    override val preferences: Flow<TahmidxVisualPreferences> = dataStore.data.map { stored ->
        TahmidxVisualPreferences(
            themeMode = resolveThemeMode(stored[THEME_MODE], stored[LEGACY_DARK_THEME]),
            reduceMotion = stored[REDUCE_MOTION] ?: false,
        )
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    override suspend fun setReduceMotion(enabled: Boolean) {
        dataStore.edit { it[REDUCE_MOTION] = enabled }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LEGACY_DARK_THEME = booleanPreferencesKey("dark_theme")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    }
}
