package com.tahmidx.vpn

import com.tahmidx.vpn.data.speedtest.InMemorySpeedTestHistoryStore
import com.tahmidx.vpn.data.speedtest.NetworkPath
import com.tahmidx.vpn.data.speedtest.SpeedTestEngine
import com.tahmidx.vpn.data.speedtest.SpeedTestHistoryCodec
import com.tahmidx.vpn.data.speedtest.SpeedTestLimits
import com.tahmidx.vpn.data.speedtest.SpeedTestMath
import com.tahmidx.vpn.data.speedtest.SpeedTestProbe
import com.tahmidx.vpn.data.speedtest.SpeedTestResult
import com.tahmidx.vpn.data.speedtest.SpeedTestStage
import com.tahmidx.vpn.data.speedtest.TransferMeasurement
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class SpeedTestTest {
    @Test
    fun `mbps uses actual bytes and monotonic elapsed time`() {
        // 1,250,000 bytes in 100 ms = 100 Mbps
        assertEquals(100.0, SpeedTestMath.mbps(1_250_000, 100_000_000), 0.001)
        assertEquals(0.0, SpeedTestMath.mbps(0, 1_000_000), 0.0)
        assertEquals(0.0, SpeedTestMath.mbps(1000, 0), 0.0)
    }

    @Test
    fun `latency average and jitter use measured samples`() {
        val samples = listOf(20L, 24L, 22L, 30L)
        assertEquals(24.0, SpeedTestMath.average(samples), 0.001)
        // |24-20| + |22-24| + |30-22| = 14 over 3 intervals = 4.666...
        assertEquals(14.0 / 3.0, SpeedTestMath.jitter(samples), 0.001)
        assertEquals(0.0, SpeedTestMath.jitter(listOf(10L)), 0.0)
    }

    @Test
    fun `engine measures latency download and upload and reports stages`() = runTest {
        val probe = FakeProbe()
        val engine = SpeedTestEngine(probe, SpeedTestLimits())
        val stages = mutableListOf<SpeedTestStage>()
        val outcome = engine.run(onStage = { stages += it })
        assertNotNull(outcome)
        assertEquals(10.0, outcome!!.downloadMbps, 0.01)
        assertEquals(5.0, outcome.uploadMbps, 0.01)
        assertEquals(22.0, outcome.latencyMs, 0.01)
        assertTrue(stages.containsAll(listOf(SpeedTestStage.LATENCY, SpeedTestStage.DOWNLOAD, SpeedTestStage.UPLOAD, SpeedTestStage.DONE)))
    }

    @Test
    fun `engine fails cleanly when latency endpoint fails`() = runTest {
        val probe = FakeProbe().apply { latency = emptyList() }
        assertNull(SpeedTestEngine(probe).run())
    }

    @Test
    fun `engine fails cleanly when download or upload is below minimum bytes`() = runTest {
        val probe = FakeProbe().apply { downloadBytes = 100 }
        assertNull(SpeedTestEngine(probe).run())
        val probe2 = FakeProbe().apply { uploadBytes = 100 }
        assertNull(SpeedTestEngine(probe2).run())
    }

    @Test
    fun `engine enforces configured data and duration limits`() = runTest {
        val limits = SpeedTestLimits(
            downloadMaxBytes = 1_000_000,
            uploadMaxBytes = 500_000,
            downloadMaxMillis = 4_000,
            uploadMaxMillis = 3_000,
            latencySamples = 3,
            latencyTimeoutMillis = 1_500,
        )
        val probe = FakeProbe()
        SpeedTestEngine(probe, limits).run()
        assertEquals(1_000_000L, probe.downloadMaxBytes)
        assertEquals(500_000L, probe.uploadMaxBytes)
        assertEquals(4_000L, probe.downloadMaxMillis)
        assertEquals(3_000L, probe.uploadMaxMillis)
        assertEquals(3, probe.latencyCount)
        assertEquals(1_500L, probe.latencyTimeout)
    }

    @Test
    fun `history codec persists result details and corrupt data is safe`() {
        val result = result("1", 1_000L, 50.0)
        val decoded = SpeedTestHistoryCodec.decode(SpeedTestHistoryCodec.encode(listOf(result)))
        assertEquals(listOf(result), decoded)
        assertEquals(emptyList<SpeedTestResult>(), SpeedTestHistoryCodec.decode("bad"))
        assertEquals(emptyList<SpeedTestResult>(), SpeedTestHistoryCodec.decode(null))
    }

    @Test
    fun `history add sorts newest first and enforces bound`() {
        var list = emptyList<SpeedTestResult>()
        for (i in 1..120) {
            list = SpeedTestHistoryCodec.add(list, result(i.toString(), i.toLong(), i.toDouble()))
        }
        assertEquals(SpeedTestHistoryCodec.MAX_ENTRIES, list.size)
        assertEquals("120", list.first().id)
        assertEquals("21", list.last().id)
        // Adding an existing id replaces, never duplicates.
        val replaced = SpeedTestHistoryCodec.add(list, result("120", 999L, 1.0))
        assertEquals(SpeedTestHistoryCodec.MAX_ENTRIES, replaced.size)
        assertEquals(1, replaced.count { it.id == "120" })
    }

    @Test
    fun `history store supports add delete clear`() = runTest {
        val store = InMemorySpeedTestHistoryStore()
        store.add(result("a", 1_000, 10.0))
        store.add(result("b", 2_000, 20.0))
        assertEquals(2, store.history.first().size)
        store.delete("a")
        assertEquals(listOf("b"), store.history.first().map { it.id })
        store.clear()
        assertTrue(store.history.first().isEmpty())
    }

    @Test
    fun `network path classification is honest about split tunnelling and unknown paths`() {
        assertEquals(NetworkPath.DIRECT, com.tahmidx.vpn.data.speedtest.SpeedTestPathClassifier.classify(false, "1.1.1.1", "1.1.1.1"))
        assertEquals(NetworkPath.VPN, com.tahmidx.vpn.data.speedtest.SpeedTestPathClassifier.classify(true, "203.0.113.5", "192.0.2.9"))
        assertEquals(NetworkPath.SPLIT_BYPASS, com.tahmidx.vpn.data.speedtest.SpeedTestPathClassifier.classify(true, "192.0.2.9", "192.0.2.9"))
        assertEquals(NetworkPath.UNVERIFIED, com.tahmidx.vpn.data.speedtest.SpeedTestPathClassifier.classify(true, null, "192.0.2.9"))
    }

    private fun result(id: String, timestamp: Long, download: Double) = SpeedTestResult(
        id = id,
        timestampEpochMs = timestamp,
        downloadMbps = download,
        uploadMbps = download / 2,
        latencyMs = 20.0,
        jitterMs = 2.0,
        endpoint = "speed.cloudflare.com",
        vpnConnected = true,
        vpnServerId = 7L,
        vpnServerLocation = "India · Chennai-premium",
        networkPath = NetworkPath.VPN,
        exitIp = "203.0.113.5",
    )

    private class FakeProbe : SpeedTestProbe {
        override val endpointLabel = "speed.cloudflare.com"
        var latency: List<Long> = listOf(18L, 22L, 20L, 30L, 20L)
        var downloadBytes = 1_250_000L // 10 Mbps at 1 s
        var uploadBytes = 625_000L // 5 Mbps at 1 s
        var latencyCount = 0
        var latencyTimeout = 0L
        var downloadMaxBytes: Long? = null
        var downloadMaxMillis: Long? = null
        var uploadMaxBytes: Long? = null
        var uploadMaxMillis: Long? = null

        override suspend fun latencySamples(count: Int, timeoutMillis: Long): List<Long> {
            latencyCount = count
            latencyTimeout = timeoutMillis
            return latency
        }

        override suspend fun download(
            maxBytes: Long,
            maxDurationMillis: Long,
            onProgress: (Long, Long) -> Unit,
        ): TransferMeasurement? {
            downloadMaxBytes = maxBytes
            downloadMaxMillis = maxDurationMillis
            onProgress(downloadBytes, 1_000)
            return TransferMeasurement(downloadBytes, 1_000_000_000L)
        }

        override suspend fun upload(
            maxBytes: Long,
            maxDurationMillis: Long,
            onProgress: (Long, Long) -> Unit,
        ): TransferMeasurement? {
            uploadMaxBytes = maxBytes
            uploadMaxMillis = maxDurationMillis
            onProgress(uploadBytes, 1_000)
            return TransferMeasurement(uploadBytes, 1_000_000_000L)
        }
    }
}
