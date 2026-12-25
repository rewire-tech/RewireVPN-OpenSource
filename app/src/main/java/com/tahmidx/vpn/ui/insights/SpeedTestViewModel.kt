package com.tahmidx.vpn.ui.insights

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.data.speedtest.DataStoreSpeedTestHistoryStore
import com.tahmidx.vpn.data.speedtest.HttpSpeedTestProbe
import com.tahmidx.vpn.data.speedtest.NetworkPath
import com.tahmidx.vpn.data.speedtest.PathProbeResult
import com.tahmidx.vpn.data.speedtest.SpeedTestEngine
import com.tahmidx.vpn.data.speedtest.SpeedTestHistoryStore
import com.tahmidx.vpn.data.speedtest.SpeedTestLimits
import com.tahmidx.vpn.data.speedtest.SpeedTestMath
import com.tahmidx.vpn.data.speedtest.SpeedTestOutcome
import com.tahmidx.vpn.data.speedtest.SpeedTestProbe
import com.tahmidx.vpn.data.speedtest.SpeedTestResult
import com.tahmidx.vpn.data.speedtest.SpeedTestStage
import com.tahmidx.vpn.data.speedtest.SpeedTestNetwork
import com.tahmidx.vpn.data.speedtest.SpeedTestPathVerifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class SpeedTestUiState(
    val stage: SpeedTestStage? = null,
    val running: Boolean = false,
    val liveMbps: Double = 0.0,
    val progress: Float = 0f,
    val path: NetworkPath? = null,
    val exitIp: String? = null,
    val lastResult: SpeedTestResult? = null,
    val message: String? = null,
    val pendingMobileData: Boolean = false,
    val pendingEstimatedMegabytes: Double = 0.0,
)

private data class SpeedRequest(
    val vpnConnected: Boolean,
    val serverId: Long?,
    val serverLocation: String?,
)

class SpeedTestViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val historyStore: SpeedTestHistoryStore = DataStoreSpeedTestHistoryStore(application)
    private val probe: SpeedTestProbe = HttpSpeedTestProbe()
    private val pathVerifier = SpeedTestPathVerifier(application)
    private val limits = SpeedTestLimits()
    private val engine = SpeedTestEngine(probe, limits)

    val history: StateFlow<List<SpeedTestResult>> = historyStore.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val mutableState = MutableStateFlow(SpeedTestUiState())
    val state: StateFlow<SpeedTestUiState> = mutableState.asStateFlow()

    private var runJob: Job? = null
    private var pendingRequest: SpeedRequest? = null

    /** Explicit user action only. Never starts a test automatically. */
    fun requestStart(vpnConnected: Boolean, serverId: Long?, serverLocation: String?) {
        if (mutableState.value.running) return
        val request = SpeedRequest(vpnConnected, serverId, serverLocation)
        if (SpeedTestNetwork.underlyingIsCellular(getApplication())) {
            pendingRequest = request
            mutableState.update {
                it.copy(
                    pendingMobileData = true,
                    pendingEstimatedMegabytes = limits.estimatedMaxMegabytes,
                    message = null,
                )
            }
        } else {
            begin(request)
        }
    }

    fun confirmMobileData() {
        val request = pendingRequest ?: return
        pendingRequest = null
        mutableState.update { it.copy(pendingMobileData = false) }
        begin(request)
    }

    fun dismissMobileDataWarning() {
        pendingRequest = null
        mutableState.update { it.copy(pendingMobileData = false) }
    }

    private fun begin(request: SpeedRequest) {
        runJob?.cancel()
        mutableState.update {
            SpeedTestUiState(
                stage = SpeedTestStage.PATH,
                running = true,
                lastResult = it.lastResult,
            )
        }
        runJob = viewModelScope.launch {
            val pathResult = withContext(Dispatchers.IO) { verifyPath(request) }
            mutableState.update {
                it.copy(
                    stage = SpeedTestStage.LATENCY,
                    path = pathResult.path,
                    exitIp = pathResult.exitIp,
                )
            }
            var lastProgressUpdate = 0L
            val outcome: SpeedTestOutcome? = try {
                engine.run(
                    onStage = { stage ->
                        mutableState.update { current ->
                            current.copy(stage = stage, progress = 0f, liveMbps = 0.0)
                        }
                    },
                    onProgress = { stage, bytes, elapsedMillis ->
                        val mbps = if (elapsedMillis > 0) SpeedTestMath.mbps(bytes, elapsedMillis * 1_000_000L) else 0.0
                        if (elapsedMillis - lastProgressUpdate >= 100 || elapsedMillis == 0L) {
                            lastProgressUpdate = elapsedMillis
                            val fraction = when (stage) {
                                SpeedTestStage.DOWNLOAD -> (bytes.toFloat() / limits.downloadMaxBytes).coerceIn(0f, 1f)
                                SpeedTestStage.UPLOAD -> (bytes.toFloat() / limits.uploadMaxBytes).coerceIn(0f, 1f)
                                else -> 0f
                            }
                            mutableState.update {
                                it.copy(stage = stage, liveMbps = mbps, progress = fraction)
                            }
                        }
                    },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (outcome == null) {
                mutableState.update {
                    it.copy(
                        running = false,
                        stage = null,
                        liveMbps = 0.0,
                        progress = 0f,
                        message = "Speed test failed. Check your connection and try again.",
                    )
                }
                return@launch
            }
            val result = SpeedTestResult(
                id = UUID.randomUUID().toString(),
                timestampEpochMs = System.currentTimeMillis(),
                downloadMbps = outcome.downloadMbps,
                uploadMbps = outcome.uploadMbps,
                latencyMs = outcome.latencyMs,
                jitterMs = outcome.jitterMs,
                endpoint = outcome.endpoint,
                vpnConnected = request.vpnConnected,
                vpnServerId = if (request.vpnConnected) request.serverId else null,
                vpnServerLocation = if (request.vpnConnected) request.serverLocation else null,
                networkPath = pathResult.path,
                exitIp = pathResult.exitIp,
            )
            historyStore.add(result)
            mutableState.update {
                it.copy(
                    running = false,
                    stage = null,
                    liveMbps = 0.0,
                    progress = 0f,
                    lastResult = result,
                    message = null,
                )
            }
        }
    }

    private suspend fun verifyPath(request: SpeedRequest): PathProbeResult = withContext(Dispatchers.IO) {
        coroutineScope {
            val defaultDeferred = async {
                runCatching { pathVerifier.probeDefault() }.getOrNull()
            }
            val underlyingDeferred = if (request.vpnConnected) {
                async {
                    runCatching { pathVerifier.probeUnderlying() }.getOrNull()
                }
            } else {
                null
            }
            val defaultIp = defaultDeferred.await()
            val underlyingIp = underlyingDeferred?.await()
            val path = pathVerifier.classify(request.vpnConnected, defaultIp, underlyingIp)
            PathProbeResult(path, defaultIp)
        }
    }

    fun cancelTest() {
        runJob?.cancel()
        runJob = null
        pendingRequest = null
        mutableState.update {
            it.copy(
                running = false,
                stage = null,
                liveMbps = 0.0,
                progress = 0f,
                pendingMobileData = false,
                message = "Test cancelled.",
            )
        }
    }

    fun deleteResult(id: String) {
        viewModelScope.launch { historyStore.delete(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { historyStore.clear() }
    }

    override fun onCleared() {
        runJob?.cancel()
        super.onCleared()
    }
}
