package com.tahmidx.vpn.vpn

import android.net.TrafficStats
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import java.io.File

/** Reads the VPN interface counters exposed by the kernel. */
interface TrafficSource {
    fun sample(): TrafficSample?
}

/**
 * Real tunnel counters for the OpenVPN interface.
 *
 * On API 31+ this uses `TrafficStats.getRxBytes(iface)`. On older releases that
 * API does not exist, so the same kernel counters are read from sysfs, with
 * `/proc/net/dev` as a fallback. The numbers are always the bytes that crossed
 * the tunnel interface, never a speed test and never another app's traffic.
 * A missing interface or unreadable counters return null so the UI can show an
 * explicit unavailable state.
 */
class TunTrafficSource(private val interfaceName: String = "tun0") : TrafficSource {
    override fun sample(): TrafficSample? {
        // Read the kernel interface counters directly first. TrafficStats'
        // per-interface lookup was observed on API 36 returning a much larger
        // aggregate than the real tun0 counters; sysfs/procfs are the exact
        // bytes that crossed the tunnel interface. TrafficStats remains the
        // last-resort fallback if both virtual files are unreadable.
        val sysfs = sysfsCounters()
        val proc = if (sysfs == null) procNetDevCounters() else null
        val platform = if (sysfs == null && proc == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            platformCounters()
        } else {
            null
        }
        val counters = sysfs ?: proc ?: platform ?: return null
        val (rx, tx) = counters
        if (rx < 0 || tx < 0) return null
        return TrafficSample(rxBytes = rx, txBytes = tx, atMillis = SystemClock.elapsedRealtime())
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun platformCounters(): Pair<Long, Long>? {
        val rx = TrafficStats.getRxBytes(interfaceName)
        val tx = TrafficStats.getTxBytes(interfaceName)
        if (rx < 0 || tx < 0) return null
        return rx to tx
    }

    private fun sysfsCounters(): Pair<Long, Long>? {
        val rx = readLong("/sys/class/net/$interfaceName/statistics/rx_bytes") ?: return null
        val tx = readLong("/sys/class/net/$interfaceName/statistics/tx_bytes") ?: return null
        return rx to tx
    }

    private fun procNetDevCounters(): Pair<Long, Long>? = runCatching {
        val line = File("/proc/net/dev").readLines()
            .firstOrNull { it.substringBefore(':').trim() == interfaceName }
            ?: return@runCatching null
        val fields = line.substringAfter(':').trim().split(Regex("\\s+"))
        if (fields.size < 9) return@runCatching null
        fields[0].toLong() to fields[8].toLong()
    }.getOrNull()

    private fun readLong(path: String): Long? =
        runCatching { File(path).readText().trim().toLong() }.getOrNull()
}
