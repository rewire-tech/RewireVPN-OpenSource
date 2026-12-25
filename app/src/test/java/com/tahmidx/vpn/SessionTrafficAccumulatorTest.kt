package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.SessionTrafficAccumulator
import com.tahmidx.vpn.vpn.TrafficSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTrafficAccumulatorTest {
    @Test
    fun `first sample only anchors a baseline and never adds aggregate history`() {
        val acc = SessionTrafficAccumulator()
        val first = acc.record(TrafficSample(rxBytes = 73_000_000, txBytes = 34_000_000, atMillis = 1_000))
        assertFalse(first.hasBaseline)
        assertNull(first.rates)
        assertEquals(0L, first.rxDelta)
        assertEquals(0L, first.txDelta)
        assertEquals(0L, acc.totals.rxBytes)
        assertEquals(0L, acc.totals.txBytes)
    }

    @Test
    fun `subsequent deltas accumulate real session bytes and rates`() {
        val acc = SessionTrafficAccumulator()
        acc.record(TrafficSample(73_000_000, 34_000_000, 1_000))
        val step = acc.record(TrafficSample(73_002_000, 34_001_000, 3_000))
        assertTrue(step.hasBaseline)
        assertEquals(2_000L, step.rxDelta)
        assertEquals(1_000L, step.txDelta)
        assertEquals(2_000L, step.elapsedMillis)
        assertEquals(1_000L, step.rates?.downloadBytesPerSecond)
        assertEquals(500L, step.rates?.uploadBytesPerSecond)
        assertEquals(2_000L, acc.totals.rxBytes)
        assertEquals(1_000L, acc.totals.txBytes)
    }

    @Test
    fun `counter reset rebaselines without a negative or aggregate spike`() {
        val acc = SessionTrafficAccumulator()
        acc.record(TrafficSample(73_000_000, 34_000_000, 1_000))
        acc.record(TrafficSample(73_001_000, 34_000_500, 2_000))
        // Simulated recreated interface with much smaller counters.
        val reset = acc.record(TrafficSample(500, 200, 3_000))
        assertTrue(reset.hasBaseline)
        assertEquals(0L, reset.rxDelta)
        assertEquals(0L, reset.txDelta)
        assertEquals(1_000L, acc.totals.rxBytes)
        assertEquals(500L, acc.totals.txBytes)
        val after = acc.record(TrafficSample(800, 500, 4_000))
        assertEquals(300L, after.rxDelta)
        assertEquals(300L, after.txDelta)
        assertEquals(1_300L, acc.totals.rxBytes)
        assertEquals(800L, acc.totals.txBytes)
    }

    @Test
    fun `reset clears baseline and totals`() {
        val acc = SessionTrafficAccumulator()
        acc.record(TrafficSample(100, 100, 1_000))
        acc.record(TrafficSample(200, 150, 2_000))
        acc.reset()
        assertEquals(0L, acc.totals.rxBytes)
        assertEquals(0L, acc.totals.txBytes)
        val firstAfterReset = acc.record(TrafficSample(5_000, 5_000, 3_000))
        assertFalse(firstAfterReset.hasBaseline)
        assertEquals(0L, acc.totals.rxBytes)
    }
}
