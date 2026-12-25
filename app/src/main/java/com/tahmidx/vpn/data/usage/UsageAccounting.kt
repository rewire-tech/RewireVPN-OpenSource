package com.tahmidx.vpn.data.usage

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Serializable
data class UsageTotals(
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val connectedMillis: Long = 0L,
) {
    val totalBytes: Long get() = rxBytes + txBytes

    operator fun plus(other: UsageTotals) = UsageTotals(
        rxBytes = rxBytes + other.rxBytes,
        txBytes = txBytes + other.txBytes,
        connectedMillis = connectedMillis + other.connectedMillis,
    )
}

@Serializable
data class UsageLedger(
    val days: Map<String, UsageTotals> = emptyMap(),
    /** serverId (string key) -> local date -> totals. */
    val serverDays: Map<String, Map<String, UsageTotals>> = emptyMap(),
    val total: UsageTotals = UsageTotals(),
    val updatedAtEpochMs: Long = 0L,
)

enum class UsagePeriod(val label: String) {
    CURRENT_SESSION("Current session"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 days"),
    LAST_30_DAYS("Last 30 days"),
    ALL_TIME("All time"),
}

data class DailyUsage(val date: LocalDate, val totals: UsageTotals)

data class ServerUsage(val serverId: Long, val totals: UsageTotals)

data class UsageSummary(
    val period: UsagePeriod,
    val totals: UsageTotals,
    val daily: List<DailyUsage>,
    val perServer: List<ServerUsage>,
    val hasHistoricalData: Boolean,
)

/**
 * Pure, deterministic traffic accounting.
 *
 * Byte/time deltas are supplied by the VPN service from real tunnel counters.
 * Negative or zero deltas are ignored defensively. A sample that spans local
 * midnight is split proportionally across the affected local dates, so daily
 * totals, 7/30-day ranges and all-time totals stay consistent. Day keys use
 * the device's local calendar date; a timezone change only affects new samples
 * and never rewrites or drops previously stored days.
 */
object UsageAccounting {
    fun dayKey(epochMillis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toString()

    fun localDate(epochMillis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun applyDelta(
        ledger: UsageLedger,
        endEpochMillis: Long,
        zone: ZoneId,
        serverId: Long?,
        rxDelta: Long,
        txDelta: Long,
        connectedMillis: Long,
    ): UsageLedger {
        val rx = rxDelta.coerceAtLeast(0L)
        val tx = txDelta.coerceAtLeast(0L)
        val duration = connectedMillis.coerceAtLeast(0L)
        if (rx == 0L && tx == 0L && duration == 0L) return ledger

        val days = ledger.days.toMutableMap()
        val serverDays = ledger.serverDays.mapValues { it.value.toMutableMap() }.toMutableMap()
        val serverKey = serverId?.toString()

        fun addSegment(dayKey: String, segRx: Long, segTx: Long, segMs: Long) {
            val current = days[dayKey] ?: UsageTotals()
            days[dayKey] = current + UsageTotals(segRx, segTx, segMs)
            if (serverKey != null) {
                val perDate = serverDays.getOrPut(serverKey) { mutableMapOf() }
                perDate[dayKey] = (perDate[dayKey] ?: UsageTotals()) + UsageTotals(segRx, segTx, segMs)
            }
        }

        if (duration == 0L) {
            addSegment(dayKey(endEpochMillis, zone), rx, tx, 0L)
        } else {
            val end = endEpochMillis.coerceAtLeast(0L)
            val start = (end - duration).coerceAtLeast(0L)
            val actualSpan = (end - start).coerceAtLeast(1L)
            var cursor = start
            var remainingRx = rx
            var remainingTx = tx
            var remainingMs = duration
            while (cursor < end) {
                val zoned = Instant.ofEpochMilli(cursor).atZone(zone)
                val nextMidnight = zoned.toLocalDate().plusDays(1)
                    .atStartOfDay(zone).toInstant().toEpochMilli()
                val segmentEnd = minOf(end, nextMidnight)
                val segmentMs = (segmentEnd - cursor).coerceAtLeast(0L)
                val isLast = segmentEnd >= end
                val segRx = if (isLast) remainingRx else rx * segmentMs / actualSpan
                val segTx = if (isLast) remainingTx else tx * segmentMs / actualSpan
                val segDuration = if (isLast) remainingMs else duration * segmentMs / actualSpan
                addSegment(zoned.toLocalDate().toString(), segRx, segTx, segDuration)
                remainingRx -= segRx
                remainingTx -= segTx
                remainingMs -= segDuration
                cursor = segmentEnd
            }
        }

        return ledger.copy(
            days = days,
            serverDays = serverDays,
            total = ledger.total + UsageTotals(rx, tx, duration),
            updatedAtEpochMs = endEpochMillis,
        )
    }
}

object UsageAggregator {
    fun summarize(
        ledger: UsageLedger,
        period: UsagePeriod,
        liveSession: UsageTotals,
        nowEpochMillis: Long,
        zone: ZoneId,
        chartDays: Int = if (period == UsagePeriod.LAST_30_DAYS || period == UsagePeriod.ALL_TIME) 30 else 7,
    ): UsageSummary {
        val today = UsageAccounting.localDate(nowEpochMillis, zone)
        val days = when (period) {
            UsagePeriod.CURRENT_SESSION -> 0
            UsagePeriod.TODAY -> 1
            UsagePeriod.LAST_7_DAYS -> 7
            UsagePeriod.LAST_30_DAYS -> 30
            UsagePeriod.ALL_TIME -> 0
        }
        val dateKeys = when (period) {
            UsagePeriod.TODAY -> listOf(today.toString())
            UsagePeriod.LAST_7_DAYS -> (6 downTo 0).map { today.minusDays(it.toLong()).toString() }
            UsagePeriod.LAST_30_DAYS -> (29 downTo 0).map { today.minusDays(it.toLong()).toString() }
            else -> null
        }

        val totals = when (period) {
            UsagePeriod.CURRENT_SESSION -> liveSession
            UsagePeriod.TODAY, UsagePeriod.LAST_7_DAYS, UsagePeriod.LAST_30_DAYS ->
                dateKeys.orEmpty().fold(UsageTotals()) { acc, key -> acc + (ledger.days[key] ?: UsageTotals()) }
            UsagePeriod.ALL_TIME -> ledger.total
        }

        val trend = (chartDays - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            DailyUsage(date, ledger.days[date.toString()] ?: UsageTotals())
        }

        val perServer = if (period == UsagePeriod.CURRENT_SESSION) {
            emptyList()
        } else {
            ledger.serverDays.mapNotNull { (key, byDate) ->
                val id = key.toLongOrNull() ?: return@mapNotNull null
                val scoped = if (dateKeys == null) {
                    byDate.values.fold(UsageTotals()) { acc, item -> acc + item }
                } else {
                    dateKeys.fold(UsageTotals()) { acc, date -> acc + (byDate[date] ?: UsageTotals()) }
                }
                if (scoped.totalBytes == 0L && scoped.connectedMillis == 0L) null
                else ServerUsage(id, scoped)
            }.sortedByDescending { it.totals.totalBytes }
        }

        return UsageSummary(
            period = period,
            totals = totals,
            daily = trend,
            perServer = perServer,
            hasHistoricalData = ledger.total.connectedMillis > 0L || ledger.total.totalBytes > 0L,
        )
    }
}
