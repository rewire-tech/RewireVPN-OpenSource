package com.tahmidx.vpn.data

import java.util.Locale

/**
 * Locale-independent formatting for connection metrics.
 *
 * Rates are live interface throughput (bytes/second), never a speed test.
 * Formatting is pure so it can be unit tested.
 */
object MetricFormat {
    fun bytesPerSecond(bytesPerSecond: Long?): String {
        if (bytesPerSecond == null || bytesPerSecond < 0) return "—"
        val perSecond = bytesPerSecond.toDouble()
        return when {
            bytesPerSecond < 1024 -> "${bytesPerSecond} B/s"
            perSecond < 1024 * 1024 -> scaled(perSecond / 1024) + " KB/s"
            perSecond < 1024L * 1024 * 1024 -> scaled(perSecond / (1024 * 1024)) + " MB/s"
            else -> scaled(perSecond / (1024.0 * 1024 * 1024)) + " GB/s"
        }
    }

    fun bytes(total: Long?): String {
        if (total == null || total < 0) return "—"
        val value = total.toDouble()
        return when {
            total < 1024 -> "$total B"
            value < 1024 * 1024 -> scaled(value / 1024) + " KB"
            value < 1024L * 1024 * 1024 -> scaled(value / (1024 * 1024)) + " MB"
            else -> scaled(value / (1024.0 * 1024 * 1024)) + " GB"
        }
    }

    fun duration(totalSeconds: Long?): String {
        if (totalSeconds == null || totalSeconds < 0) return "—"
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    fun milliseconds(value: Long?): String = if (value == null || value < 0) "—" else "$value ms"

    private fun scaled(value: Double): String {
        val rounded = Math.round(value * 10) / 10.0
        return if (rounded >= 100 || rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.ROOT, "%.1f", rounded)
        }
    }
}
