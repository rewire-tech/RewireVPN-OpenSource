package com.tahmidx.vpn.vpn

/** One reading of the tunnel interface counters. */
data class TrafficSample(val rxBytes: Long, val txBytes: Long, val atMillis: Long)

data class TrafficRates(
    val downloadBytesPerSecond: Long,
    val uploadBytesPerSecond: Long,
    val totalRxBytes: Long,
    val totalTxBytes: Long,
)

/**
 * Converts timestamped interface counters into throughput.
 *
 * A single sample cannot produce a rate. Negative deltas mean the interface
 * was recreated, so the counters are treated as a fresh baseline instead of
 * being reported as a huge or negative number.
 */
object TrafficRateCalculator {
    fun rates(previous: TrafficSample?, current: TrafficSample): TrafficRates? {
        if (current.rxBytes < 0 || current.txBytes < 0) return null
        if (previous == null) return null
        val elapsed = current.atMillis - previous.atMillis
        if (elapsed <= 0) return null

        val rxDelta = current.rxBytes - previous.rxBytes
        val txDelta = current.txBytes - previous.txBytes
        if (rxDelta < 0 || txDelta < 0) {
            return TrafficRates(0, 0, current.rxBytes, current.txBytes)
        }

        return TrafficRates(
            downloadBytesPerSecond = rxDelta * 1000 / elapsed,
            uploadBytesPerSecond = txDelta * 1000 / elapsed,
            totalRxBytes = current.rxBytes,
            totalTxBytes = current.txBytes,
        )
    }
}

data class SessionTrafficTotals(val rxBytes: Long, val txBytes: Long)

data class SessionTrafficStep(
    val rates: TrafficRates?,
    val rxDelta: Long,
    val txDelta: Long,
    val elapsedMillis: Long,
    val hasBaseline: Boolean,
)

/**
 * Anchors tunnel counters at the first post-connect sample and accumulates only
 * real deltas. This is required because on API 36 TrafficStats' per-interface
 * lookup can include stale aggregate counters from earlier tun0 instances; the
 * live kernel counter is 7–12 KB while the aggregate reads tens of MB.
 * Anchoring at the first sample removes any historical baseline without
 * changing the underlying byte accounting, and negative deltas (counter reset)
 * simply establish a new baseline rather than jumping upward.
 */
class SessionTrafficAccumulator {
    private var previous: TrafficSample? = null
    var totals: SessionTrafficTotals = SessionTrafficTotals(0L, 0L)
        private set

    fun record(sample: TrafficSample): SessionTrafficStep {
        val prev = previous
        previous = sample
        val rates = TrafficRateCalculator.rates(prev, sample)
        if (prev == null) {
            return SessionTrafficStep(rates = null, rxDelta = 0L, txDelta = 0L, elapsedMillis = 0L, hasBaseline = false)
        }
        val rxDelta = if (sample.rxBytes >= prev.rxBytes) sample.rxBytes - prev.rxBytes else 0L
        val txDelta = if (sample.txBytes >= prev.txBytes) sample.txBytes - prev.txBytes else 0L
        val elapsed = (sample.atMillis - prev.atMillis).coerceAtLeast(0L)
        totals = SessionTrafficTotals(
            rxBytes = totals.rxBytes + rxDelta,
            txBytes = totals.txBytes + txDelta,
        )
        return SessionTrafficStep(
            rates = rates,
            rxDelta = rxDelta,
            txDelta = txDelta,
            elapsedMillis = elapsed,
            hasBaseline = true,
        )
    }

    fun reset() {
        previous = null
        totals = SessionTrafficTotals(0L, 0L)
    }
}
