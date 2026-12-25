package com.tahmidx.vpn

import com.tahmidx.vpn.data.MetricFormat
import com.tahmidx.vpn.vpn.TrafficRateCalculator
import com.tahmidx.vpn.vpn.TrafficSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrafficRateCalculatorTest {
    @Test
    fun `rate uses the elapsed time between samples`() {
        val previous = TrafficSample(rxBytes = 1_000, txBytes = 500, atMillis = 1_000)
        val current = TrafficSample(rxBytes = 3_000, txBytes = 1_500, atMillis = 3_000)

        val rates = TrafficRateCalculator.rates(previous, current)

        assertEquals(1_000L, rates?.downloadBytesPerSecond)
        assertEquals(500L, rates?.uploadBytesPerSecond)
        assertEquals(3_000L, rates?.totalRxBytes)
        assertEquals(1_500L, rates?.totalTxBytes)
    }

    @Test
    fun `a single sample cannot produce a rate`() {
        assertNull(TrafficRateCalculator.rates(null, TrafficSample(100, 100, 5_000)))
    }

    @Test
    fun `zero elapsed time is ignored`() {
        val sample = TrafficSample(100, 100, 5_000)
        assertNull(TrafficRateCalculator.rates(sample, sample.copy(rxBytes = 200, txBytes = 200)))
    }

    @Test
    fun `interface recreation resets the baseline instead of reporting a spike`() {
        val previous = TrafficSample(rxBytes = 90_000, txBytes = 40_000, atMillis = 1_000)
        val recreated = TrafficSample(rxBytes = 200, txBytes = 100, atMillis = 2_000)

        val rates = TrafficRateCalculator.rates(previous, recreated)

        assertEquals(0L, rates?.downloadBytesPerSecond)
        assertEquals(0L, rates?.uploadBytesPerSecond)
        assertEquals(200L, rates?.totalRxBytes)
        assertEquals(100L, rates?.totalTxBytes)
    }

    @Test
    fun `unsupported counters are rejected`() {
        assertNull(TrafficRateCalculator.rates(null, TrafficSample(-1, -1, 1_000)))
        assertNull(TrafficRateCalculator.rates(null, TrafficSample(10, -1, 1_000)))
    }

    @Test
    fun `formatting distinguishes rates from totals`() {
        assertEquals("0 B/s", MetricFormat.bytesPerSecond(0))
        assertEquals("512 B/s", MetricFormat.bytesPerSecond(512))
        assertEquals("1 KB/s", MetricFormat.bytesPerSecond(1_024))
        assertEquals("1.5 KB/s", MetricFormat.bytesPerSecond(1_536))
        assertEquals("1.2 MB/s", MetricFormat.bytesPerSecond(1_258_291))
        assertEquals("—", MetricFormat.bytesPerSecond(null))
        assertEquals("1.5 KB", MetricFormat.bytes(1_536))
        assertEquals("—", MetricFormat.bytes(null))
    }

    @Test
    fun `duration and latency formatting`() {
        assertEquals("0:05", MetricFormat.duration(5))
        assertEquals("1:02", MetricFormat.duration(62))
        assertEquals("1:02:03", MetricFormat.duration(3_723))
        assertEquals("—", MetricFormat.duration(null))
        assertEquals("42 ms", MetricFormat.milliseconds(42))
        assertEquals("—", MetricFormat.milliseconds(null))
    }
}
