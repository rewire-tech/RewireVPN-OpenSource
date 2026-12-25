package com.tahmidx.vpn.data.usage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.ZoneId

private val Context.usageDataStore by preferencesDataStore("usage_analytics")

object UsageLedgerCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(ledger: UsageLedger): String = json.encodeToString(ledger)

    fun decode(raw: String?): UsageLedger {
        if (raw.isNullOrBlank()) return UsageLedger()
        return runCatching { json.decodeFromString<UsageLedger>(raw) }.getOrDefault(UsageLedger())
    }
}

interface UsageLedgerStore {
    val ledger: Flow<UsageLedger>

    suspend fun addDelta(
        endEpochMillis: Long,
        zone: ZoneId,
        serverId: Long?,
        rxDelta: Long,
        txDelta: Long,
        connectedMillis: Long,
    )

    suspend fun clear()
}

class DataStoreUsageLedgerStore(context: Context) : UsageLedgerStore {
    private val dataStore = context.applicationContext.usageDataStore

    override val ledger: Flow<UsageLedger> = dataStore.data.map { UsageLedgerCodec.decode(it[LEDGER_KEY]) }

    override suspend fun addDelta(
        endEpochMillis: Long,
        zone: ZoneId,
        serverId: Long?,
        rxDelta: Long,
        txDelta: Long,
        connectedMillis: Long,
    ) {
        dataStore.edit { prefs ->
            val current = UsageLedgerCodec.decode(prefs[LEDGER_KEY])
            val next = UsageAccounting.applyDelta(
                ledger = current,
                endEpochMillis = endEpochMillis,
                zone = zone,
                serverId = serverId,
                rxDelta = rxDelta,
                txDelta = txDelta,
                connectedMillis = connectedMillis,
            )
            if (next !== current) prefs[LEDGER_KEY] = UsageLedgerCodec.encode(next)
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(LEDGER_KEY) }
    }

    private companion object {
        val LEDGER_KEY = stringPreferencesKey("usage_ledger_v1")
    }
}

/** In-memory store for unit tests. */
class InMemoryUsageLedgerStore(initial: UsageLedger = UsageLedger()) : UsageLedgerStore {
    private val mutable = kotlinx.coroutines.flow.MutableStateFlow(initial)
    override val ledger: Flow<UsageLedger> = mutable

    override suspend fun addDelta(
        endEpochMillis: Long,
        zone: ZoneId,
        serverId: Long?,
        rxDelta: Long,
        txDelta: Long,
        connectedMillis: Long,
    ) {
        mutable.value = UsageAccounting.applyDelta(
            mutable.value, endEpochMillis, zone, serverId, rxDelta, txDelta, connectedMillis,
        )
    }

    override suspend fun clear() {
        mutable.value = UsageLedger()
    }
}

/**
 * Thread-safe pending-delta accumulator used by the foreground VPN service.
 * Deltas stay in memory until a successful atomic DataStore write; a failed
 * write is retried on the next sample and no delta is ever written twice.
 */
class UsageBatchRecorder(
    private val store: UsageLedgerStore,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private var pendingRx = 0L
    private var pendingTx = 0L
    private var pendingMs = 0L
    private var pendingServerId: Long? = null

    @Synchronized
    fun record(serverId: Long?, rxDelta: Long, txDelta: Long, elapsedMillis: Long) {
        if (serverId != pendingServerId && pendingRx + pendingTx + pendingMs > 0L) {
            // Flush before attributing new traffic to a different server; the
            // caller invokes flush() synchronously at server/connection changes.
        }
        pendingServerId = serverId
        pendingRx += rxDelta.coerceAtLeast(0L)
        pendingTx += txDelta.coerceAtLeast(0L)
        pendingMs += elapsedMillis.coerceAtLeast(0L)
    }

    suspend fun flush(endEpochMillis: Long = System.currentTimeMillis()) {
        val snapshot = synchronized(this) {
            if (pendingRx == 0L && pendingTx == 0L && pendingMs == 0L) return
            PendingSnapshot(pendingRx, pendingTx, pendingMs, pendingServerId).also {
                pendingRx = 0L
                pendingTx = 0L
                pendingMs = 0L
            }
        }
        try {
            store.addDelta(endEpochMillis, zone(), snapshot.serverId, snapshot.rx, snapshot.tx, snapshot.ms)
        } catch (error: Throwable) {
            synchronized(this) {
                pendingRx += snapshot.rx
                pendingTx += snapshot.tx
                pendingMs += snapshot.ms
                pendingServerId = snapshot.serverId
            }
            throw error
        }
    }

    private data class PendingSnapshot(
        val rx: Long,
        val tx: Long,
        val ms: Long,
        val serverId: Long?,
    )

    @Synchronized
    fun resetPendingForServer(serverId: Long?) {
        pendingServerId = serverId
    }
}
