package com.tahmidx.vpn.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lastServerContext by preferencesDataStore("last_server")

/** Remembers only the last successfully connected server identifier. */
interface LastServerStore {
    val lastServerId: Flow<Long?>

    suspend fun setLastServerId(serverId: Long)

    suspend fun clear()
}

class DataStoreLastServerStore(context: Context) : LastServerStore {
    private val dataStore = context.applicationContext.lastServerContext

    override val lastServerId: Flow<Long?> = dataStore.data.map { it[LAST_SERVER_ID] }

    override suspend fun setLastServerId(serverId: Long) {
        dataStore.edit { it[LAST_SERVER_ID] = serverId }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(LAST_SERVER_ID) }
    }

    private companion object {
        val LAST_SERVER_ID = longPreferencesKey("last_successful_server_id")
    }
}
