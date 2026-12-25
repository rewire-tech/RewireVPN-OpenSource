package com.tahmidx.vpn.data.speedtest

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToLong

@Serializable
enum class NetworkPath {
    VPN,
    DIRECT,
    SPLIT_BYPASS,
    UNVERIFIED,
}

@Serializable
data class SpeedTestResult(
    val id: String,
    val timestampEpochMs: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val latencyMs: Double,
    val jitterMs: Double,
    val endpoint: String,
    val vpnConnected: Boolean,
    val vpnServerId: Long? = null,
    val vpnServerLocation: String? = null,
    val networkPath: NetworkPath = NetworkPath.DIRECT,
    val exitIp: String? = null,
)

data class TransferMeasurement(val bytes: Long, val elapsedNanos: Long) {
    val mbps: Double get() = SpeedTestMath.mbps(bytes, elapsedNanos)
}

data class SpeedTestOutcome(
    val downloadMbps: Double,
    val uploadMbps: Double,
    val latencyMs: Double,
    val jitterMs: Double,
    val endpoint: String,
)

enum class SpeedTestStage(val label: String) {
    PATH("Checking network path"),
    LATENCY("Measuring latency"),
    DOWNLOAD("Download"),
    UPLOAD("Upload"),
    DONE("Complete"),
}

data class SpeedTestLimits(
    val downloadMaxBytes: Long = 10_000_000L,
    val uploadMaxBytes: Long = 4_000_000L,
    val downloadMaxMillis: Long = 12_000L,
    val uploadMaxMillis: Long = 10_000L,
    val latencySamples: Int = 5,
    val latencyTimeoutMillis: Long = 12_000L,
    val minimumTransferBytes: Long = 64 * 1024L,
) {
    /** Conservative mobile-data estimate shown in the warning. */
    val estimatedMaxMegabytes: Double
        get() = (downloadMaxBytes + uploadMaxBytes) / 1_000_000.0
}

object SpeedTestMath {
    fun mbps(bytes: Long, elapsedNanos: Long): Double {
        if (bytes <= 0L || elapsedNanos <= 0L) return 0.0
        val seconds = elapsedNanos / 1_000_000_000.0
        return (bytes * 8.0 / seconds / 1_000_000.0).coerceAtLeast(0.0)
    }

    fun average(samples: List<Long>): Double =
        if (samples.isEmpty()) 0.0 else samples.average()

    /** Mean absolute difference between consecutive latency samples. */
    fun jitter(samples: List<Long>): Double {
        if (samples.size < 2) return 0.0
        var total = 0.0
        for (index in 1 until samples.size) {
            total += abs(samples[index] - samples[index - 1]).toDouble()
        }
        return total / (samples.size - 1)
    }

    fun round1(value: Double): Double = (value * 10.0).roundToLong() / 10.0
}

interface SpeedTestProbe {
    val endpointLabel: String
    suspend fun latencySamples(count: Int, timeoutMillis: Long): List<Long>
    suspend fun download(
        maxBytes: Long,
        maxDurationMillis: Long,
        onProgress: (bytes: Long, elapsedMillis: Long) -> Unit,
    ): TransferMeasurement?

    suspend fun upload(
        maxBytes: Long,
        maxDurationMillis: Long,
        onProgress: (bytes: Long, elapsedMillis: Long) -> Unit,
    ): TransferMeasurement?
}

class SpeedTestEngine(
    private val probe: SpeedTestProbe,
    private val limits: SpeedTestLimits = SpeedTestLimits(),
) {
    suspend fun run(
        onStage: (SpeedTestStage) -> Unit = {},
        onProgress: (stage: SpeedTestStage, bytes: Long, elapsedMillis: Long) -> Unit = { _, _, _ -> },
    ): SpeedTestOutcome? {
        onStage(SpeedTestStage.LATENCY)
        val latencies = probe.latencySamples(limits.latencySamples, limits.latencyTimeoutMillis)
            .takeIf { it.isNotEmpty() } ?: return null
        val latency = SpeedTestMath.average(latencies)
        val jitter = SpeedTestMath.jitter(latencies)

        onStage(SpeedTestStage.DOWNLOAD)
        val download = probe.download(
            limits.downloadMaxBytes,
            limits.downloadMaxMillis,
        ) { bytes, elapsed -> onProgress(SpeedTestStage.DOWNLOAD, bytes, elapsed) } ?: return null
        if (download.bytes < limits.minimumTransferBytes) return null

        onStage(SpeedTestStage.UPLOAD)
        val upload = probe.upload(
            limits.uploadMaxBytes,
            limits.uploadMaxMillis,
        ) { bytes, elapsed -> onProgress(SpeedTestStage.UPLOAD, bytes, elapsed) } ?: return null
        if (upload.bytes < limits.minimumTransferBytes) return null

        onStage(SpeedTestStage.DONE)
        return SpeedTestOutcome(
            downloadMbps = SpeedTestMath.round1(download.mbps),
            uploadMbps = SpeedTestMath.round1(upload.mbps),
            latencyMs = SpeedTestMath.round1(latency),
            jitterMs = SpeedTestMath.round1(jitter),
            endpoint = probe.endpointLabel,
        )
    }
}
