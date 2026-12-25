package com.tahmidx.vpn.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet6Address
import java.util.concurrent.TimeUnit

/** One measured HTTPS round trip to the public IP echo service. */
data class EgressSample(val publicIp: String, val elapsedMs: Long)

interface EgressProbe {
    suspend fun probe(): EgressSample?
}

object NetworkAddresses {
    private val IPV4 = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$",
    )

    fun isIpLiteral(value: String): Boolean {
        val candidate = value.trim()
        if (IPV4.matches(candidate)) return true
        if (!candidate.contains(':')) return false
        // Parsing an IPv6 literal does not perform DNS resolution.
        return runCatching { java.net.InetAddress.getByName(candidate) }.getOrNull() is Inet6Address
    }
}

/**
 * Reports the current public exit address and the real round-trip time of the
 * request that produced it.
 *
 * When the tunnel is up the app's default network is the VPN, so this is the
 * VPN exit identity. Both values come from one measured HTTPS request: the
 * latency is an observed HTTPS round trip, never a synthetic or ICMP value.
 */
class HttpsEgressProbe(
    private val endpoint: String = "https://api.ipify.org",
) : EgressProbe {
    private val client = OkHttpClient.Builder()
        // Never reuse a pre-tunnel socket: the exit-IP probe must use the
        // current default network after a connect or server switch.
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    override suspend fun probe(): EgressSample? = withContext(Dispatchers.IO) {
        runCatching {
            val started = System.nanoTime()
            val request = Request.Builder()
                .url(endpoint)
                .header("Accept", "text/plain")
                .header("Cache-Control", "no-cache")
                .header("Connection", "close")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val address = response.body?.string()?.trim()
                if (address == null || !NetworkAddresses.isIpLiteral(address)) return@use null
                EgressSample(address, (System.nanoTime() - started) / 1_000_000)
            }
        }.getOrNull()
    }
}
