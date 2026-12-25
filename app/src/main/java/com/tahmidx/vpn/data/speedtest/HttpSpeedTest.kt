package com.tahmidx.vpn.data.speedtest

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.tahmidx.vpn.data.net.NetworkAddresses
import com.tahmidx.vpn.data.net.UnderlyingNetworkDns
import com.tahmidx.vpn.data.net.UnderlyingNetworkSocketFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Real HTTPS speed test transport using Cloudflare's public speed-test
 * endpoints (`speed.cloudflare.com`). These are public, unauthenticated
 * endpoints intended for throughput measurement. No production Rewire
 * infrastructure is contacted or modified.
 *
 * Measurements are actual transferred bytes over monotonic elapsed time, with
 * caching disabled and identity content encoding. Every transfer is bounded by
 * both a byte ceiling and a duration ceiling and supports cancellation.
 */
class HttpSpeedTestProbe(
    private val baseUrl: String = DEFAULT_BASE_URL,
) : SpeedTestProbe {
    override val endpointLabel: String = "speed.cloudflare.com"

    private val ipv4PreferredDns = Ipv4PreferredDns

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .cache(null)
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
        .dns(ipv4PreferredDns)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * Latency samples intentionally reuse one keep-alive connection after the
     * warm-up request so the measured value is HTTP round-trip time rather than
     * repeated TCP/TLS handshakes. Transfer tests keep the fresh-connection
     * client above.
     */
    private val latencyClient: OkHttpClient = OkHttpClient.Builder()
        .cache(null)
        .connectionPool(ConnectionPool(2, 5, TimeUnit.MINUTES))
        .dns(ipv4PreferredDns)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private fun timedClient(callTimeoutMillis: Long): OkHttpClient =
        baseClient.newBuilder()
            .callTimeout(callTimeoutMillis.coerceAtLeast(500L), TimeUnit.MILLISECONDS)
            .build()

    private fun timedLatencyClient(callTimeoutMillis: Long): OkHttpClient =
        latencyClient.newBuilder()
            .callTimeout(callTimeoutMillis.coerceAtLeast(500L), TimeUnit.MILLISECONDS)
            .build()

    private fun cacheBustedRequest(path: String): Request = Request.Builder()
        .url("$baseUrl$path")
        .header("Cache-Control", "no-cache, no-store")
        .header("Pragma", "no-cache")
        .header("Accept-Encoding", "identity")
        .build()

    override suspend fun latencySamples(count: Int, timeoutMillis: Long): List<Long> =
        withContext(Dispatchers.IO) {
            if (count <= 0) return@withContext emptyList()
            val out = ArrayList<Long>(count)
            // One warm-up request establishes DNS/TCP/TLS outside the sample.
            latencyOnce(timeoutMillis) ?: return@withContext emptyList()
            repeat(count) {
                currentCoroutineContext().ensureActive()
                val sample = latencyOnce(timeoutMillis)
                if (sample != null) out += sample
            }
            out
        }

    private fun latencyOnce(timeoutMillis: Long): Long? {
        val call = timedLatencyClient(timeoutMillis).newCall(
            cacheBustedRequest("/__down?bytes=0&measId=${UUID.randomUUID()}"),
        )
        val started = System.nanoTime()
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    android.util.Log.w("RewireSpeedTest", "latency HTTP ${response.code}")
                    return null
                }
                response.body?.string()
                ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0L)
            }
        } catch (error: Exception) {
            android.util.Log.w("RewireSpeedTest", "latency failed: ${error.javaClass.simpleName}: ${error.message?.take(120)}")
            null
        }
    }

    override suspend fun download(
        maxBytes: Long,
        maxDurationMillis: Long,
        onProgress: (bytes: Long, elapsedMillis: Long) -> Unit,
    ): TransferMeasurement? = withContext(Dispatchers.IO) {
        val call = timedClient(maxDurationMillis).newCall(
            cacheBustedRequest("/__down?bytes=$maxBytes&measId=${UUID.randomUUID()}"),
        )
        val job = currentCoroutineContext()[kotlinx.coroutines.Job]
        val cancelHandle = job?.invokeOnCompletion { if (it != null) call.cancel() }
        val started = System.nanoTime()
        var bytes = 0L
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    android.util.Log.w("RewireSpeedTest", "download HTTP ${response.code}")
                    return@withContext null
                }
                val source = response.body?.source() ?: return@withContext null
                val buffer = ByteArray(64 * 1024)
                while (bytes < maxBytes && currentCoroutineContext().isActive) {
                    val elapsedNanos = System.nanoTime() - started
                    if (elapsedNanos >= maxDurationMillis * 1_000_000L) break
                    val toRead = minOf(buffer.size.toLong(), maxBytes - bytes).toInt()
                    val read = source.read(buffer, 0, toRead)
                    if (read == -1) break
                    bytes += read
                    onProgress(bytes, elapsedNanos / 1_000_000L)
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: IOException) {
            if (!currentCoroutineContext().isActive) throw CancellationException()
            android.util.Log.w("RewireSpeedTest", "download interrupted after $bytes bytes: ${error.javaClass.simpleName}: ${error.message?.take(120)}")
        } finally {
            cancelHandle?.dispose()
        }
        val elapsedNanos = System.nanoTime() - started
        val minimum = 64 * 1024L
        if (bytes < minimum || elapsedNanos <= 0L) null else TransferMeasurement(bytes, elapsedNanos)
    }

    override suspend fun upload(
        maxBytes: Long,
        maxDurationMillis: Long,
        onProgress: (bytes: Long, elapsedMillis: Long) -> Unit,
    ): TransferMeasurement? = withContext(Dispatchers.IO) {
        val written = AtomicLong(0L)
        val started = System.nanoTime()
        val job = currentCoroutineContext()[kotlinx.coroutines.Job]
        val requestBody = UploadRequestBody(
            maxBytes = maxBytes,
            maxDurationMillis = maxDurationMillis,
            startedNanos = started,
            written = written,
            isActive = { job?.isActive ?: true },
            onProgress = onProgress,
        )
        val request = Request.Builder()
            .url("$baseUrl/__up?measId=${UUID.randomUUID()}")
            .header("Cache-Control", "no-cache, no-store")
            .header("Accept-Encoding", "identity")
            .post(requestBody)
            .build()
        val call = timedClient(maxDurationMillis).newCall(request)
        val cancelHandle = job?.invokeOnCompletion { if (it != null) call.cancel() }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    android.util.Log.w("RewireSpeedTest", "upload HTTP ${response.code}")
                    return@withContext null
                }
                response.body?.string()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: IOException) {
            if (!currentCoroutineContext().isActive) throw CancellationException()
            android.util.Log.w("RewireSpeedTest", "upload interrupted after ${written.get()} bytes: ${error.javaClass.simpleName}: ${error.message?.take(120)}")
        } finally {
            cancelHandle?.dispose()
        }
        val elapsedNanos = System.nanoTime() - started
        val bytes = written.get()
        val minimum = 64 * 1024L
        if (bytes < minimum || elapsedNanos <= 0L) null else TransferMeasurement(bytes, elapsedNanos)
    }

    private class UploadRequestBody(
        private val maxBytes: Long,
        private val maxDurationMillis: Long,
        private val startedNanos: Long,
        private val written: AtomicLong,
        private val isActive: () -> Boolean,
        private val onProgress: (bytes: Long, elapsedMillis: Long) -> Unit,
    ) : RequestBody() {
        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength(): Long = maxBytes
        override fun isOneShot(): Boolean = true

        override fun writeTo(sink: BufferedSink) {
            val buffer = ByteArray(64 * 1024) { index -> ((index * 31 + 17) and 0xFF).toByte() }
            var sent = 0L
            while (sent < maxBytes) {
                val elapsedNanos = System.nanoTime() - startedNanos
                if (!isActive() || elapsedNanos >= maxDurationMillis * 1_000_000L) {
                    throw IOException("Upload measurement limit reached")
                }
                val chunk = minOf(buffer.size.toLong(), maxBytes - sent).toInt()
                sink.write(buffer, 0, chunk)
                sent += chunk
                written.set(sent)
                onProgress(sent, elapsedNanos / 1_000_000L)
            }
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://speed.cloudflare.com"
    }
}

/**
 * The VPN tunnel is IPv4-only (no IPv6 address/route is configured), so IPv4
 * answers are tried first. This avoids waiting for an IPv6 connect timeout
 * before falling back to the working tunnel address. Networks that only return
 * IPv6 still receive their original addresses.
 */
object Ipv4PreferredDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> =
        Dns.SYSTEM.lookup(hostname).sortedBy { if (it is Inet4Address) 0 else 1 }
}

data class PathProbeResult(val path: NetworkPath, val exitIp: String?)

/**
 * Verifies the path actually used by the app's default sockets. When VPN is
 * connected, the default egress IP is compared against an independently
 * measured underlying-network egress IP: different IPs confirm tunnel transit;
 * equal IPs indicate split tunnelling or another bypass, and the UI labels it
 * honestly instead of claiming VPN transit.
 */
class SpeedTestPathVerifier(private val context: Context) {
    private val ipEndpoint = "https://api.ipify.org"

    fun probeDefault(): String? = probe(useUnderlying = false)

    fun probeUnderlying(): String? = probe(useUnderlying = true)

    private fun probe(useUnderlying: Boolean): String? = runCatching {
        val builder = OkHttpClient.Builder()
            .cache(null)
            .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
            .dns(Ipv4PreferredDns)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
        if (useUnderlying) {
            builder.socketFactory(UnderlyingNetworkSocketFactory(context.applicationContext))
            builder.dns(UnderlyingNetworkDns(context.applicationContext))
        }
        val request = Request.Builder()
            .url(ipEndpoint)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Accept", "text/plain")
            .header("Cache-Control", "no-cache")
            .header("Connection", "close")
            .build()
        builder.build().newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val value = response.body?.string()?.trim()
            if (value != null && NetworkAddresses.isIpLiteral(value)) value else null
        }
    }.getOrNull()

    fun classify(vpnConnected: Boolean, defaultIp: String?, underlyingIp: String?): NetworkPath =
        SpeedTestPathClassifier.classify(vpnConnected, defaultIp, underlyingIp)
}

object SpeedTestPathClassifier {
    fun classify(vpnConnected: Boolean, defaultIp: String?, underlyingIp: String?): NetworkPath = when {
        !vpnConnected -> NetworkPath.DIRECT
        defaultIp != null && underlyingIp != null && defaultIp != underlyingIp -> NetworkPath.VPN
        defaultIp != null && underlyingIp != null && defaultIp == underlyingIp -> NetworkPath.SPLIT_BYPASS
        else -> NetworkPath.UNVERIFIED
    }
}

object SpeedTestNetwork {
    /** True when the underlying non-VPN transport is cellular. */
    fun underlyingIsCellular(context: Context): Boolean = runCatching {
        val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return false
        val active = manager.activeNetwork
        val activeCaps = active?.let { manager.getNetworkCapabilities(it) }
        if (activeCaps != null &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        ) {
            return true
        }
        manager.allNetworks.any { network ->
            val caps = manager.getNetworkCapabilities(network) ?: return@any false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        }
    }.getOrDefault(false)
}
