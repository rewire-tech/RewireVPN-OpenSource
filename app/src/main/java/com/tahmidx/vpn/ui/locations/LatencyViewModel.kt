package com.tahmidx.vpn.ui.locations

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.net.UnderlyingNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * On-demand TCP connect latency for servers the user expands. Never probes on
 * recomposition and never fabricates a value: a server with no reliable TCP
 * endpoint simply has no latency label. Results are cached briefly in memory.
 */
class LatencyViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableLatencies = MutableStateFlow<Map<Long, Long>>(emptyMap())
    val latencies: StateFlow<Map<Long, Long>> = mutableLatencies.asStateFlow()
    private val measuredAt = mutableMapOf<Long, Long>()
    private val attempted = mutableSetOf<Long>()
    private val gate = Semaphore(3)

    fun request(servers: List<CatalogServer>) {
        val now = SystemClock.elapsedRealtime()
        servers.forEach { server ->
            if (!server.connectionAvailable || server.hostnameOrIp.isBlank() || server.port !in 1..65535) return@forEach
            val last = measuredAt[server.id]
            if (last != null && now - last < CACHE_MILLIS) return@forEach
            if (server.id in attempted && last == null) return@forEach
            measuredAt[server.id] = now
            attempted += server.id
            viewModelScope.launch {
                val latency = gate.withPermit { probe(server.hostnameOrIp, server.port) }
                if (latency != null) {
                    mutableLatencies.update { it + (server.id to latency) }
                }
            }
        }
    }

    private suspend fun probe(host: String, port: Int): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val socket = Socket()
            try {
                UnderlyingNetwork.current(getApplication())?.let { network ->
                    runCatching { network.bindSocket(socket) }
                }
                val started = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), TIMEOUT_MILLIS)
                ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L)
            } finally {
                runCatching { socket.close() }
            }
        }.getOrNull()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 1_200
        const val CACHE_MILLIS = 5 * 60_000L
    }
}
