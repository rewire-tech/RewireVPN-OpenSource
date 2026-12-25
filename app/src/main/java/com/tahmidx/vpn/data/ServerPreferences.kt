package com.tahmidx.vpn.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.serverPreferencesContext by preferencesDataStore("server_preferences")

enum class ServerSelectionMode { AUTO, MANUAL }

data class ServerPreferencesState(
    /** null means this installation has not been migrated yet. */
    val mode: ServerSelectionMode? = null,
    val manualServerId: Long? = null,
    val favoriteServerIds: Set<Long> = emptySet(),
) {
    val effectiveMode: ServerSelectionMode get() = mode ?: ServerSelectionMode.AUTO
}

interface ServerPreferencesStore {
    val state: Flow<ServerPreferencesState>
    suspend fun initialize(lastConnectedServerId: Long?)
    suspend fun setAutomatic()
    suspend fun setManual(serverId: Long)
    suspend fun setFavorite(serverId: Long, favorite: Boolean)
    suspend fun setFavorites(serverIds: Set<Long>)
}

class DataStoreServerPreferencesStore(context: Context) : ServerPreferencesStore {
    private val dataStore = context.applicationContext.serverPreferencesContext

    override val state: Flow<ServerPreferencesState> = dataStore.data.map { stored ->
        ServerPreferencesState(
            mode = stored[MODE]?.let { raw -> ServerSelectionMode.entries.firstOrNull { it.name == raw } },
            manualServerId = stored[MANUAL_SERVER_ID],
            favoriteServerIds = stored[FAVORITE_SERVER_IDS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet(),
        )
    }

    /**
     * One-time mode migration. Fresh installs start in Automatic; an existing
     * installation that already remembered a manual server keeps it selected in
     * Manual mode so the upgrade does not silently replace the chosen endpoint.
     * Existing favorites and privacy preferences are untouched.
     */
    override suspend fun initialize(lastConnectedServerId: Long?) {
        dataStore.edit { prefs ->
            if (prefs[MODE] == null) {
                if (lastConnectedServerId != null) {
                    prefs[MODE] = ServerSelectionMode.MANUAL.name
                    if (prefs[MANUAL_SERVER_ID] == null) prefs[MANUAL_SERVER_ID] = lastConnectedServerId
                } else {
                    prefs[MODE] = ServerSelectionMode.AUTO.name
                }
            }
        }
    }

    override suspend fun setAutomatic() {
        dataStore.edit {
            it[MODE] = ServerSelectionMode.AUTO.name
            it.remove(MANUAL_SERVER_ID)
        }
    }

    override suspend fun setManual(serverId: Long) {
        dataStore.edit {
            it[MODE] = ServerSelectionMode.MANUAL.name
            it[MANUAL_SERVER_ID] = serverId
        }
    }

    override suspend fun setFavorite(serverId: Long, favorite: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[FAVORITE_SERVER_IDS].orEmpty().toMutableSet()
            if (favorite) current += serverId.toString() else current -= serverId.toString()
            prefs[FAVORITE_SERVER_IDS] = current
        }
    }

    override suspend fun setFavorites(serverIds: Set<Long>) {
        dataStore.edit { it[FAVORITE_SERVER_IDS] = serverIds.map { id -> id.toString() }.toSet() }
    }

    private companion object {
        val MODE = stringPreferencesKey("selection_mode")
        val MANUAL_SERVER_ID = longPreferencesKey("manual_server_id")
        val FAVORITE_SERVER_IDS = stringSetPreferencesKey("favorite_server_ids")
    }
}

/** In-memory store used by unit tests and previews. */
class InMemoryServerPreferencesStore(
    initial: ServerPreferencesState = ServerPreferencesState(),
) : ServerPreferencesStore {
    private val mutable = kotlinx.coroutines.flow.MutableStateFlow(initial)
    override val state: Flow<ServerPreferencesState> = mutable

    override suspend fun initialize(lastConnectedServerId: Long?) {
        val current = mutable.value
        if (current.mode != null) return
        mutable.value = if (lastConnectedServerId != null) {
            current.copy(mode = ServerSelectionMode.MANUAL, manualServerId = current.manualServerId ?: lastConnectedServerId)
        } else {
            current.copy(mode = ServerSelectionMode.AUTO)
        }
    }

    override suspend fun setAutomatic() {
        mutable.value = mutable.value.copy(mode = ServerSelectionMode.AUTO, manualServerId = null)
    }

    override suspend fun setManual(serverId: Long) {
        mutable.value = mutable.value.copy(mode = ServerSelectionMode.MANUAL, manualServerId = serverId)
    }

    override suspend fun setFavorite(serverId: Long, favorite: Boolean) {
        val next = mutable.value.favoriteServerIds.toMutableSet()
        if (favorite) next += serverId else next -= serverId
        mutable.value = mutable.value.copy(favoriteServerIds = next)
    }

    override suspend fun setFavorites(serverIds: Set<Long>) {
        mutable.value = mutable.value.copy(favoriteServerIds = serverIds)
    }
}

/** Convenience read used by the Quick Settings path. */
suspend fun ServerPreferencesStore.currentState(): ServerPreferencesState = state.first()
