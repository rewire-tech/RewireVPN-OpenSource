package com.tahmidx.vpn.vpn

import android.os.SystemClock
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.ServerAvailability
import kotlin.random.Random

/**
 * Pure automatic-server chooser.
 *
 * Only healthy, connectable, non-maintenance servers are eligible. When more
 * than one candidate exists the immediately previous endpoint is avoided; if
 * only one exists it is used. No fabricated servers or availability are ever
 * created here.
 */
object AutoServerSelector {
    const val MAX_PREPARATION_ATTEMPTS = 3

    fun isEligible(server: CatalogServer): Boolean =
        server.connectionAvailable && server.availability == ServerAvailability.Available

    fun eligible(candidates: List<CatalogServer>): List<CatalogServer> =
        candidates.filter(::isEligible)

    fun select(
        candidates: List<CatalogServer>,
        lastConnectedServerId: Long?,
        excludedIds: Set<Long> = emptySet(),
        random: Random = Random.Default,
    ): CatalogServer? {
        val pool = eligible(candidates).filterNot { it.id in excludedIds }
        if (pool.isEmpty()) return null
        if (pool.size == 1) return pool.first()
        val varied = pool.filterNot { it.id == lastConnectedServerId }
        val choicePool = varied.ifEmpty { pool }
        return choicePool[random.nextInt(choicePool.size)]
    }
}

/**
 * Short-lived, in-memory health memory for failed connection attempts.
 * It is intentionally not persisted: a process restart gives every server a
 * clean chance, while a burst of retries avoids a just-failed endpoint.
 */
class AutoServerHealth(
    private val nowMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
) {
    private val failures = mutableMapOf<Long, Long>()

    @Synchronized
    fun markFailure(serverId: Long) {
        failures[serverId] = nowMillis()
        pruneLocked()
    }

    @Synchronized
    fun markSuccess(serverId: Long) {
        failures.remove(serverId)
    }

    @Synchronized
    fun isTemporarilyExcluded(serverId: Long): Boolean {
        pruneLocked()
        return failures.containsKey(serverId)
    }

    @Synchronized
    fun reset() {
        failures.clear()
    }

    @Synchronized
    fun healthy(candidates: List<CatalogServer>): List<CatalogServer> {
        pruneLocked()
        return AutoServerSelector.eligible(candidates).filterNot { it.id in failures }
    }

    private fun pruneLocked() {
        val now = nowMillis()
        val iterator = failures.entries.iterator()
        while (iterator.hasNext()) {
            if (now - iterator.next().value >= cooldownMillis) iterator.remove()
        }
    }

    companion object {
        const val DEFAULT_COOLDOWN_MILLIS = 5 * 60_000L
    }
}

/** Process-wide health memory shared by Home, Locations and Quick Settings. */
object AutoServerFailures {
    val health: AutoServerHealth = AutoServerHealth()
}
