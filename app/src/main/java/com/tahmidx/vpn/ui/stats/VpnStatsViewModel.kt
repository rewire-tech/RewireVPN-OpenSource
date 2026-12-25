package com.tahmidx.vpn.ui.stats

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.data.net.EgressProbe
import com.tahmidx.vpn.data.net.HttpsEgressProbe
import com.tahmidx.vpn.vpn.TrafficRateCalculator
import com.tahmidx.vpn.vpn.TrafficSample
import com.tahmidx.vpn.vpn.TrafficSource
import com.tahmidx.vpn.vpn.TunTrafficSource
import com.tahmidx.vpn.vpn.VpnConnectionManager
import com.tahmidx.vpn.vpn.VpnConnectionState
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TrafficPoint(
    val downloadBytesPerSecond: Long,
    val uploadBytesPerSecond: Long,
    val atElapsedMillis: Long,
)

data class VpnStatsUiState(
    val downloadBytesPerSecond: Long? = null,
    val uploadBytesPerSecond: Long? = null,
    val totalRxBytes: Long? = null,
    val totalTxBytes: Long? = null,
    val sessionSeconds: Long? = null,
    val publicIp: String? = null,
    val ipChecked: Boolean = false,
    val pingMs: Long? = null,
    val history: List<TrafficPoint> = emptyList(),
)

object VpnStatsPolicy {
    const val MAX_HISTORY_POINTS = 60
    fun shouldPoll(foreground: Boolean, connected: Boolean): Boolean = foreground && connected
    fun cleared(): VpnStatsUiState = VpnStatsUiState()
}

/**
 * Live tunnel statistics.
 *
 * Throughput comes from the real tunnel interface counters created by the
 * OpenVPN engine (`tun0`), sampled once per second while the app is visible and
 * connected. The exit IP and HTTPS round-trip time come from one measured
 * request, refreshed rarely. The sample loop stops entirely when disconnected
 * or backgrounded, so no polling runs when statistics are not on screen.
 */
class VpnStatsViewModel(application: Application) : AndroidViewModel(application) {
    private val source: TrafficSource = TunTrafficSource()
    private val egressProbe: EgressProbe = HttpsEgressProbe()

    private val foreground = MutableStateFlow(false)
    private val mutableState = MutableStateFlow(VpnStatsUiState())
    val state: StateFlow<VpnStatsUiState> = mutableState.asStateFlow()

    private var loop: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            combine(VpnConnectionManager.state, foreground) { connection, visible ->
                VpnStatsPolicy.shouldPoll(visible, connection is VpnConnectionState.Connected)
            }
                .distinctUntilChanged()
                .collect { active -> if (active) startLoop() else stopLoop() }
        }
    }

    fun setForeground(visible: Boolean) {
        foreground.value = visible
    }

    private fun startLoop() {
        if (loop?.isActive == true) return
        loop = viewModelScope.launch { poll() }
    }

    private fun stopLoop() {
        loop?.cancel()
        loop = null
        mutableState.value = VpnStatsPolicy.cleared()
    }

    private suspend fun poll() {
        val sessionStartElapsed = VpnConnectionManager.connectedSinceElapsed.value
            ?: SystemClock.elapsedRealtime()
        var previous: TrafficSample? = null
        var lastEgressProbe = 0L
        var probeInFlight = false
        mutableState.value = VpnStatsUiState()

        while (currentCoroutineContext().isActive) {
            val now = SystemClock.elapsedRealtime()
            val sample = source.sample()
            val rates = sample?.let { TrafficRateCalculator.rates(previous, it) }
            previous = sample

            mutableState.update { current ->
                val history = if (rates != null) {
                    (current.history + TrafficPoint(
                        downloadBytesPerSecond = rates.downloadBytesPerSecond,
                        uploadBytesPerSecond = rates.uploadBytesPerSecond,
                        atElapsedMillis = now,
                    )).takeLast(VpnStatsPolicy.MAX_HISTORY_POINTS)
                } else {
                    current.history
                }
                val sessionTotals = VpnConnectionManager.sessionTraffic.value
                current.copy(
                    downloadBytesPerSecond = rates?.downloadBytesPerSecond ?: current.downloadBytesPerSecond,
                    uploadBytesPerSecond = rates?.uploadBytesPerSecond ?: current.uploadBytesPerSecond,
                    totalRxBytes = sessionTotals.rxBytes,
                    totalTxBytes = sessionTotals.txBytes,
                    sessionSeconds = ((now - sessionStartElapsed) / 1000L).coerceAtLeast(0L),
                    history = history,
                )
            }

            if (!probeInFlight && now - lastEgressProbe >= EGRESS_INTERVAL_MS) {
                lastEgressProbe = now
                probeInFlight = true
                viewModelScope.launch {
                    val egress = egressProbe.probe()
                    mutableState.update {
                        it.copy(
                            publicIp = egress?.publicIp,
                            pingMs = egress?.elapsedMs,
                            ipChecked = true,
                        )
                    }
                    probeInFlight = false
                }
            }

            delay(SAMPLE_INTERVAL_MS)
        }
    }

    private companion object {
        const val SAMPLE_INTERVAL_MS = 1_000L
        const val EGRESS_INTERVAL_MS = 20_000L
    }
}
