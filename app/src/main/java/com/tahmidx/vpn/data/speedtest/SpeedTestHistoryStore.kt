package com.tahmidx.vpn.data.speedtest

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.speedTestHistoryDataStore by preferencesDataStore("speed_test_history")

object SpeedTestHistoryCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    const val MAX_ENTRIES = 100

    fun encode(results: List<SpeedTestResult>): String = json.encodeToString(results.take(MAX_ENTRIES))

    fun decode(raw: String?): List<SpeedTestResult> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SpeedTestResult>>(raw).take(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }

    fun add(results: List<SpeedTestResult>, result: SpeedTestResult): List<SpeedTestResult> =
        (listOf(result) + results).distinctBy { it.id }.sortedByDescending { it.timestampEpochMs }.take(MAX_ENTRIES)

    fun delete(results: List<SpeedTestResult>, id: String): List<SpeedTestResult> =
        results.filterNot { it.id == id }
}

interface SpeedTestHistoryStore {
    val history: Flow<List<SpeedTestResult>>
    suspend fun add(result: SpeedTestResult)
    suspend fun delete(id: String)
    suspend fun clear()
}

class DataStoreSpeedTestHistoryStore(context: Context) : SpeedTestHistoryStore {
    private val dataStore = context.applicationContext.speedTestHistoryDataStore

    override val history: Flow<List<SpeedTestResult>> = dataStore.data.map { prefs ->
        SpeedTestHistoryCodec.decode(prefs[HISTORY_KEY])
    }

    override suspend fun add(result: SpeedTestResult) {
        dataStore.edit { prefs ->
            val current = SpeedTestHistoryCodec.decode(prefs[HISTORY_KEY])
            prefs[HISTORY_KEY] = SpeedTestHistoryCodec.encode(SpeedTestHistoryCodec.add(current, result))
        }
    }

    override suspend fun delete(id: String) {
        dataStore.edit { prefs ->
            val current = SpeedTestHistoryCodec.decode(prefs[HISTORY_KEY])
            prefs[HISTORY_KEY] = SpeedTestHistoryCodec.encode(SpeedTestHistoryCodec.delete(current, id))
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(HISTORY_KEY) }
    }

    private companion object {
        val HISTORY_KEY = stringPreferencesKey("history_v1")
    }
}

class InMemorySpeedTestHistoryStore(initial: List<SpeedTestResult> = emptyList()) : SpeedTestHistoryStore {
    private val mutable = kotlinx.coroutines.flow.MutableStateFlow(initial)
    override val history: Flow<List<SpeedTestResult>> = mutable

    override suspend fun add(result: SpeedTestResult) {
        mutable.value = SpeedTestHistoryCodec.add(mutable.value, result)
    }

    override suspend fun delete(id: String) {
        mutable.value = SpeedTestHistoryCodec.delete(mutable.value, id)
    }

    override suspend fun clear() {
        mutable.value = emptyList()
    }
}
