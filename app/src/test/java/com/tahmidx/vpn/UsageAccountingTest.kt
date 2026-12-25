package com.tahmidx.vpn

import com.tahmidx.vpn.data.usage.InMemoryUsageLedgerStore
import com.tahmidx.vpn.data.usage.UsageAccounting
import com.tahmidx.vpn.data.usage.UsageAggregator
import com.tahmidx.vpn.data.usage.UsageBatchRecorder
import com.tahmidx.vpn.data.usage.UsageLedger
import com.tahmidx.vpn.data.usage.UsageLedgerCodec
import com.tahmidx.vpn.data.usage.UsageLedgerStore
import com.tahmidx.vpn.data.usage.UsagePeriod
import com.tahmidx.vpn.data.usage.UsageTotals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class UsageAccountingTest {
    private val utc = ZoneOffset.UTC

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int, zone: ZoneId = utc): Long =
        LocalDateTime.of(year, month, day, hour, minute, second).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `delta updates daily server and all-time totals`() {
        val now = epoch(2026, 12, 23, 12, 0, 0)
        val ledger = UsageAccounting.applyDelta(
            ledger = UsageLedger(),
            endEpochMillis = now,
            zone = utc,
            serverId = 5L,
            rxDelta = 1_000,
            txDelta = 400,
            connectedMillis = 2_000,
        )
        assertEquals(1_000L, ledger.days["2026-12-23"]?.rxBytes)
        assertEquals(400L, ledger.days["2026-12-23"]?.txBytes)
        assertEquals(2_000L, ledger.total.connectedMillis)
        assertEquals(1_000L, ledger.serverDays["5"]?.get("2026-12-23")?.rxBytes)
    }

    @Test
    fun `negative deltas and zero samples are ignored safely`() {
        val ledger = UsageLedger()
        assertSame(ledger, UsageAccounting.applyDelta(ledger, 0L, utc, 1L, 0, 0, 0))
        val after = UsageAccounting.applyDelta(ledger, 1_000L, utc, 1L, -50, -10, -5)
        assertSame(ledger, after)
    }

    @Test
    fun `sample spanning local midnight is split proportionally across days`() {
        // 4 seconds interval ending 00:00:02 UTC covers 23:59:58..00:00:02:
        // 2 seconds on Dec 23 and 2 seconds on Dec 24.
        val end = epoch(2026, 12, 24, 0, 0, 2)
        val ledger = UsageAccounting.applyDelta(
            UsageLedger(), end, utc, 7L, rxDelta = 1_000, txDelta = 2_000, connectedMillis = 4_000,
        )
        assertEquals(500L, ledger.days["2026-12-23"]?.rxBytes)
        assertEquals(500L, ledger.days["2026-12-24"]?.rxBytes)
        assertEquals(2_000L, ledger.days["2026-12-23"]?.connectedMillis)
        assertEquals(2_000L, ledger.days["2026-12-24"]?.connectedMillis)
        assertEquals(3_000L, ledger.total.totalBytes)
        assertEquals(3_000L, ledger.days.values.sumOf { it.totalBytes })
        assertEquals(4_000L, ledger.days.values.sumOf { it.connectedMillis })
    }

    @Test
    fun `day keys follow the supplied local timezone`() {
        val utcTime = epoch(2026, 12, 23, 20, 0, 0)
        val dhaka = ZoneId.of("Asia/Dhaka") // UTC+6 -> Dec 24 02:00
        val ledger = UsageAccounting.applyDelta(UsageLedger(), utcTime, dhaka, 1L, 100, 100, 1_000)
        assertNotNull(ledger.days["2026-12-24"])
        assertNull(ledger.days["2026-12-23"])
    }

    @Test
    fun `period aggregation filters today 7 days 30 days and all time`() {
        val now = epoch(2026, 12, 23, 12, 0, 0)
        var ledger = UsageLedger()
        ledger = UsageAccounting.applyDelta(ledger, epoch(2026, 12, 23, 1, 0, 0), utc, 1L, 100, 10, 1000)
        ledger = UsageAccounting.applyDelta(ledger, epoch(2026, 12, 20, 1, 0, 0), utc, 1L, 200, 20, 2000)
        ledger = UsageAccounting.applyDelta(ledger, epoch(2026, 12, 1, 1, 0, 0), utc, 2L, 400, 40, 4000)
        ledger = UsageAccounting.applyDelta(ledger, epoch(2026, 1, 1, 1, 0, 0), utc, 2L, 800, 80, 8000)

        val today = UsageAggregator.summarize(ledger, UsagePeriod.TODAY, UsageTotals(), now, utc)
        assertEquals(110L, today.totals.totalBytes)

        val week = UsageAggregator.summarize(ledger, UsagePeriod.LAST_7_DAYS, UsageTotals(), now, utc)
        assertEquals(330L, week.totals.totalBytes)

        val month = UsageAggregator.summarize(ledger, UsagePeriod.LAST_30_DAYS, UsageTotals(), now, utc)
        assertEquals(770L, month.totals.totalBytes)

        val all = UsageAggregator.summarize(ledger, UsagePeriod.ALL_TIME, UsageTotals(), now, utc)
        assertEquals(1650L, all.totals.totalBytes)
        assertEquals(15000L, all.totals.connectedMillis)
    }

    @Test
    fun `current session uses live values and per-server breakdown follows selected period`() {
        val now = epoch(2026, 12, 23, 12, 0, 0)
        val ledger = UsageAccounting.applyDelta(
            UsageLedger(), now, utc, 3L, 100, 50, 1000,
        )
        val live = UsageTotals(rxBytes = 777, txBytes = 222, connectedMillis = 3000)
        val current = UsageAggregator.summarize(ledger, UsagePeriod.CURRENT_SESSION, live, now, utc)
        assertEquals(999L, current.totals.totalBytes)
        assertTrue(current.perServer.isEmpty())
        val today = UsageAggregator.summarize(ledger, UsagePeriod.TODAY, live, now, utc)
        assertEquals(150L, today.totals.totalBytes)
        assertEquals(3L, today.perServer.single().serverId)
        assertTrue(today.hasHistoricalData)
    }

    @Test
    fun `ledger codec round trips and corrupt payload falls back to empty`() {
        val ledger = UsageLedger(
            days = mapOf("2026-12-23" to UsageTotals(10, 20, 30)),
            serverDays = mapOf("1" to mapOf("2026-12-23" to UsageTotals(10, 20, 30))),
            total = UsageTotals(10, 20, 30),
            updatedAtEpochMs = 1234,
        )
        val decoded = UsageLedgerCodec.decode(UsageLedgerCodec.encode(ledger))
        assertEquals(ledger, decoded)
        assertEquals(UsageLedger(), UsageLedgerCodec.decode("not json"))
        assertEquals(UsageLedger(), UsageLedgerCodec.decode(null))
    }

    @Test
    fun `batch recorder flushes once and does not double count after success`() = runTest {
        val store = InMemoryUsageLedgerStore()
        val recorder = UsageBatchRecorder(store) { utc }
        recorder.record(1L, 100, 50, 1000)
        recorder.record(1L, 200, 75, 2000)
        recorder.flush(epoch(2026, 12, 23, 12, 0, 0))
        recorder.flush(epoch(2026, 12, 23, 12, 0, 1))
        val ledger = store.ledger.first()
        assertEquals(300L, ledger.total.rxBytes)
        assertEquals(125L, ledger.total.txBytes)
        assertEquals(3000L, ledger.total.connectedMillis)
    }

    @Test
    fun `failed flush keeps pending deltas for retry without duplication`() = runTest {
        val delegate = InMemoryUsageLedgerStore()
        var failNext = true
        val flaky = object : UsageLedgerStore {
            override val ledger: Flow<UsageLedger> = delegate.ledger
            override suspend fun addDelta(
                endEpochMillis: Long, zone: ZoneId, serverId: Long?, rxDelta: Long, txDelta: Long, connectedMillis: Long,
            ) {
                if (failNext) {
                    failNext = false
                    throw IllegalStateException("disk busy")
                }
                delegate.addDelta(endEpochMillis, zone, serverId, rxDelta, txDelta, connectedMillis)
            }
            override suspend fun clear() = delegate.clear()
        }
        val recorder = UsageBatchRecorder(flaky) { utc }
        recorder.record(9L, 400, 100, 2000)
        runCatching { recorder.flush(epoch(2026, 12, 23, 12, 0, 0)) }
        assertEquals(0L, delegate.ledger.first().total.totalBytes)
        recorder.flush(epoch(2026, 12, 23, 12, 0, 1))
        assertEquals(500L, delegate.ledger.first().total.totalBytes)
        assertEquals(2000L, delegate.ledger.first().total.connectedMillis)
    }

    @Test
    fun `history reset clears all persisted totals`() = runTest {
        val store = InMemoryUsageLedgerStore()
        store.addDelta(epoch(2026, 12, 23, 12, 0, 0), utc, 1L, 100, 100, 1000)
        assertTrue(store.ledger.first().total.totalBytes > 0)
        store.clear()
        assertEquals(UsageLedger(), store.ledger.first())
    }
}
