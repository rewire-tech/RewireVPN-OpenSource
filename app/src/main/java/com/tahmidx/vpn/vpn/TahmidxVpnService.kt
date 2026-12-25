package com.tahmidx.vpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.ServiceCompat
import com.tahmidx.vpn.MainActivity
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.MetricFormat
import com.tahmidx.vpn.data.usage.DataStoreUsageLedgerStore
import com.tahmidx.vpn.data.usage.UsageBatchRecorder
import com.tahmidx.vpn.privacy.SystemVpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Foreground VPN service hosting the production engine.
 *
 * The service is started only after an explicit user Connect action and VPN
 * consent. It never starts itself, never enables always-on VPN, and stops
 * cleanly on user disconnect, revoke or fatal engine error.
 *
 * Commands are serialized: [phase] only moves forward through explicit
 * transitions, so repeated or interleaved Connect/Disconnect intents cannot
 * start a second native worker or tear down a session twice.
 *
 * A default-network callback asks the engine to reconnect when the underlying
 * network changes, because a `protect()`ed socket is bound to the network that
 * was current when it was created.
 */
class TahmidxVpnService : VpnService() {
    private val worker = Executors.newSingleThreadExecutor()
    private val speedExecutor = Executors.newSingleThreadScheduledExecutor()
    private var speedUpdater: ScheduledFuture<*>? = null
    private val trafficSource = TunTrafficSource()
    private val sessionTraffic = SessionTrafficAccumulator()
    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }
    private val usageRecorder by lazy {
        UsageBatchRecorder(DataStoreUsageLedgerStore(applicationContext))
    }
    private var speedTick = 0

    @Volatile
    private var engine: OpenVpn3Engine? = null

    private val phase = ServicePhaseMachine()

    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * The most recent `onStartCommand` start ID. A disconnect completes on a
     * worker thread; it must never stop the service for a newer start command
     * (for example the connect that immediately follows a server switch).
     */
    @Volatile
    private var lastStartId = 0

    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }

    private val availableNetworks = java.util.concurrent.ConcurrentHashMap.newKeySet<Network>()

    @Volatile
    private var primaryNetwork: Network? = null

    @Volatile
    private var hasSeenUnderlyingNetwork = false

    @Volatile
    private var lastNetworkReconnectAt = 0L

    /**
     * Listens to every non-VPN network. Once the tunnel is up, the app's
     * *default* network is the VPN itself, so a default-network callback would
     * never report the underlying Wi-Fi/cellular transitions we need.
     */
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (!availableNetworks.add(network)) return
            val rank = transportRank(network)
            val previous = primaryNetwork
            val isFirst = previous == null && !hasSeenUnderlyingNetwork
            hasSeenUnderlyingNetwork = true
            if (isFirst) {
                primaryNetwork = network
                Log.i(TAG, "underlying network available rank=$rank (initial)")
                return
            }
            if (previous == null || rank > transportRank(previous)) {
                primaryNetwork = network
                Log.i(TAG, "underlying network changed rank=$rank")
                requestReconnect()
            } else {
                Log.i(TAG, "additional underlying network available rank=$rank (keeping primary)")
            }
        }

        override fun onLost(network: Network) {
            if (!availableNetworks.remove(network)) return
            if (primaryNetwork != network) {
                Log.i(TAG, "non-primary underlying network lost")
                return
            }
            val replacement = availableNetworks.maxByOrNull { transportRank(it) }
            primaryNetwork = replacement
            if (replacement == null) {
                Log.i(TAG, "no underlying network left")
                if (phase.phase == ServicePhase.Connecting || phase.phase == ServicePhase.Connected) {
                    VpnConnectionManager.post(VpnConnectionState.Reconnecting(0))
                }
            } else {
                Log.i(TAG, "primary underlying network lost; switching")
                requestReconnect()
            }
        }
    }

    private fun transportRank(network: Network): Int {
        val capabilities = runCatching { connectivity.getNetworkCapabilities(network) }.getOrNull()
            ?: return 0
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> 4
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 3
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> 2
            else -> 1
        }
    }

    private fun requestReconnect() {
        if (phase.phase != ServicePhase.Connecting && phase.phase != ServicePhase.Connected) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastNetworkReconnectAt < NETWORK_RECONNECT_DEBOUNCE_MS) return
        lastNetworkReconnectAt = now
        VpnConnectionManager.post(VpnConnectionState.Reconnecting(0))
        engine?.reconnectNow()
    }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            val request = android.net.NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            connectivity.registerNetworkCallback(request, networkCallback)
        }.onSuccess {
            Log.i(TAG, "underlying-network callback registered")
        }.onFailure {
            Log.i(TAG, "network callback unavailable: ${it.javaClass.simpleName}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_SYNC_STATE) {
            // Lightweight refresh from the already-running session. Never
            // promotes to foreground or starts a connection.
            refreshSystemVpnState()
            return Service.START_NOT_STICKY
        }
        if (action != ACTION_CONNECT && action != ACTION_DISCONNECT && action != ACTION_QUICK_CONNECT && action != ACTION_RECONNECT) {
            stopSelf(startId)
            return Service.START_NOT_STICKY
        }
        lastStartId = startId
        refreshSystemVpnState()
        // Android requires startForeground() within five seconds of every
        // startForegroundService(), including starts that end up being ignored
        // (duplicate taps, connects racing a teardown). Promote first so an
        // early return can never kill the process with
        // ForegroundServiceDidNotStartInTimeException.
        if (!promoteToForeground()) {
            stopSelf(startId)
            return Service.START_NOT_STICKY
        }
        when (action) {
            ACTION_CONNECT -> handleConnect()
            ACTION_DISCONNECT -> handleDisconnect(startId)
            ACTION_QUICK_CONNECT -> handleQuickConnect(startId)
            ACTION_RECONNECT -> handleReconnect(startId)
        }
        return Service.START_NOT_STICKY
    }

    /** Returns false only when the notification could not be posted at all. */
    private fun promoteToForeground(): Boolean =
        runCatching { startAsForegroundService() }.isSuccess

    /**
     * Publishes the system's real Always-on / lockdown configuration. These
     * VpnService getters are only available inside the service, so the UI
     * consumes this instead of guessing from a local preference.
     */
    private fun refreshSystemVpnState() {
        val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                SystemVpnState(alwaysOn = isAlwaysOn, lockdown = isLockdownEnabled)
            }.getOrNull()
        } else {
            null
        }
        if (state != null) {
            VpnConnectionManager.updateSystemVpnState(state)
        } else {
            VpnConnectionManager.clearSystemVpnState()
        }
    }

    private fun handleConnect() {
        // Ignore duplicate taps and connects racing a teardown.
        if (!phase.requestConnect()) return

        val profile = VpnConnectionManager.consumePendingProfile()
        if (profile == null) {
            // Always-on VPN at boot (or a process restart) can start the service
            // without the UI handoff. Rebuild the connection from persisted
            // state instead of leaving lockdown with a dead tunnel.
            VpnConnectionManager.beginConnecting()
            fetchProfileAndStart(lastStartId)
            return
        }

        startConnection(profile)
    }

    /**
     * Silent Quick Settings path: the tile already checked the offline
     * prerequisites, so this re-validates them with live data, retrieves the
     * shared profile for the last successful server and connects without ever
     * bringing MainActivity to the foreground.
     */
    private fun handleQuickConnect(startId: Int) {
        if (!phase.requestConnect()) return
        VpnConnectionManager.beginConnecting()
        fetchProfileAndStart(startId)
    }

    /** Fetches the last server's profile, applies privacy policy and connects. */
    private fun fetchProfileAndStart(startId: Int) {
        runCatching {
            worker.execute {
                val profile = runBlocking { QuickConnect.prepareProfile(this@TahmidxVpnService) }
                if (profile == null) {
                    phase.onFinished()
                    VpnConnectionManager.reportError(
                        "Quick connect could not start. Open Rewire VPN to finish setup.",
                    )
                    if (lastStartId == startId) {
                        stopForegroundCompat()
                        stopSelf(startId)
                    }
                    return@execute
                }
                mainHandler.post {
                    // A disconnect (or a newer start) may have arrived while the
                    // profile was being fetched; never revive a stopped session.
                    if (phase.phase == ServicePhase.Connecting && lastStartId == startId) {
                        startConnection(profile)
                    } else {
                        profile.fill('\u0000')
                    }
                }
            }
        }.onFailure {
            phase.onFinished()
            VpnConnectionManager.reportError("The VPN engine is shutting down.")
            stopSelf(startId)
        }
    }

    /**
     * Applies changed DNS / split-tunnelling settings with one controlled
     * teardown followed by a silent reconnect. Never triggered implicitly by a
     * policy write; the UI asks for it only while connected.
     */
    private fun handleReconnect(startId: Int) {
        val current = engine
        if (current == null) {
            handleQuickConnect(startId)
            return
        }
        if (!phase.requestDisconnect()) return
        VpnConnectionManager.post(VpnConnectionState.Disconnecting)
        worker.execute {
            runBlocking { current.disconnect() }
            runBlocking { current.stopAndDestroy() }
            engine = null
            phase.onFinished()
            mainHandler.post {
                if (lastStartId == startId) {
                    handleQuickConnect(startId)
                }
            }
        }
    }

    private fun startConnection(profile: CharArray) {
        lateinit var newEngine: OpenVpn3Engine
        newEngine = OpenVpn3Engine(this) { state ->
            // Ignore late callbacks from a session that has already been torn
            // down or replaced; only the current engine may drive UI state.
            if (engine === newEngine) onEngineState(state)
        }
        engine = newEngine

        runCatching {
            worker.execute {
                val result = runBlocking { newEngine.connect(profile) }
                if (result is VpnEngineResult.Unavailable && VpnConnectionManager.state.value !is VpnConnectionState.Error) {
                    VpnConnectionManager.connectedServerId.value?.let { AutoServerFailures.health.markFailure(it) }
                    VpnConnectionManager.reportError(result.message)
                }
            }
        }.onFailure {
            profile.fill('\u0000')
            phase.onFinished()
            VpnConnectionManager.reportError("The VPN engine is shutting down.")
            stopSelf()
        }
    }

    private fun handleDisconnect(startId: Int) {
        if (!phase.requestDisconnect()) {
            stopSelf(startId)
            return
        }

        val current = engine
        if (current == null) {
            phase.onFinished()
            stopSelf(startId)
            return
        }

        stopSpeedUpdates()
        VpnConnectionManager.post(VpnConnectionState.Disconnecting)
        worker.execute {
            runBlocking { current.disconnect() }
            runBlocking { current.stopAndDestroy() }
            engine = null
            // Tear this start down before announcing Disconnected, otherwise a
            // switch's immediate reconnect can receive startForegroundService()
            // and then be stopped by this trailing teardown.
            if (lastStartId == startId) {
                stopForegroundCompat()
                stopSelf(startId)
            }
            phase.onFinished()
            VpnConnectionManager.post(VpnConnectionState.Disconnected)
        }
    }

    private fun onEngineState(state: VpnConnectionState) {
        val targetId = VpnConnectionManager.connectedServerId.value
        if (state is VpnConnectionState.Error && targetId != null) {
            AutoServerFailures.health.markFailure(targetId)
        }
        if (state is VpnConnectionState.Connected && targetId != null) {
            AutoServerFailures.health.markSuccess(targetId)
        }
        VpnConnectionManager.post(state)
        when (state) {
            is VpnConnectionState.Connected -> {
                phase.onConnected()
                startSpeedUpdates(targetId)
            }
            is VpnConnectionState.Disconnecting -> stopSpeedUpdates()
            is VpnConnectionState.Error -> {
                stopSpeedUpdates()
                phase.onFinished()
                stopForegroundCompat()
                stopSelf()
            }
            else -> Unit
        }
    }

    private fun onDefaultNetworkChanged(network: Network) {
        // Retained for callers that still funnel here; the underlying-network
        // callback above is the single source of transition events.
        requestReconnect()
    }

    override fun onRevoke() {
        handleDisconnect(lastStartId)
        super.onRevoke()
    }

    override fun onDestroy() {
        stopSpeedUpdates()
        speedExecutor.shutdownNow()
        runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
        val current = engine
        engine = null
        current?.destroy()
        phase.onFinished()
        worker.shutdownNow()
        if (VpnConnectionManager.state.value !is VpnConnectionState.Error) {
            VpnConnectionManager.post(VpnConnectionState.Disconnected)
        }
        VpnConnectionManager.clearSystemVpnState()
        super.onDestroy()
    }

    private fun startAsForegroundService() {
        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(getString(R.string.vpn_notification_measuring)),
            type,
        )
    }

    private fun buildNotification(contentText: String): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vpn)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun startSpeedUpdates(serverId: Long?) {
        if (speedUpdater?.isCancelled == false && speedUpdater?.isDone == false) return
        sessionTraffic.reset()
        VpnConnectionManager.updateSessionTraffic(0L, 0L)
        speedTick = 0
        usageRecorder.resetPendingForServer(serverId)
        speedUpdater = speedExecutor.scheduleWithFixedDelay(
            {
                val sample = trafficSource.sample()
                if (sample == null) {
                    updateNotification(getString(R.string.vpn_notification_speed_unavailable))
                    return@scheduleWithFixedDelay
                }
                val step = sessionTraffic.record(sample)
                val rates = step.rates

                // The first post-connect sample anchors the baseline. Some
                // API 36 devices expose aggregate tun0 statistics that include
                // historical tunnel instances, so absolute counter values are
                // never treated as current-session bytes; only real deltas are
                // accumulated for live totals and persistent accounting.
                if (step.hasBaseline) {
                    val activeServerId = VpnConnectionManager.connectedServerId.value ?: serverId
                    usageRecorder.record(activeServerId, step.rxDelta, step.txDelta, step.elapsedMillis)
                    VpnConnectionManager.updateSessionTraffic(
                        sessionTraffic.totals.rxBytes,
                        sessionTraffic.totals.txBytes,
                    )
                    speedTick += 1
                    if (speedTick >= USAGE_FLUSH_EVERY_TICKS) {
                        speedTick = 0
                        runCatching { runBlocking(Dispatchers.IO) { usageRecorder.flush() } }
                    }
                } else {
                    VpnConnectionManager.updateSessionTraffic(0L, 0L)
                }

                val text = if (rates == null) {
                    getString(R.string.vpn_notification_measuring)
                } else {
                    getString(
                        R.string.vpn_notification_speeds,
                        MetricFormat.bytesPerSecond(rates.downloadBytesPerSecond),
                        MetricFormat.bytesPerSecond(rates.uploadBytesPerSecond),
                    )
                }
                updateNotification(text)
            },
            0L,
            SPEED_INTERVAL_SECONDS,
            TimeUnit.SECONDS,
        )
    }

    private fun stopSpeedUpdates() {
        speedUpdater?.cancel(false)
        speedUpdater = null
        sessionTraffic.reset()
        speedTick = 0
        runCatching { runBlocking(Dispatchers.IO) { usageRecorder.flush() } }
    }

    private fun updateNotification(contentText: String) {
        runCatching {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(contentText))
        }
    }

    private fun stopForegroundCompat() {
        stopSpeedUpdates()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    companion object {
        const val ACTION_CONNECT = "com.tahmidx.vpn.action.CONNECT"
        const val ACTION_DISCONNECT = "com.tahmidx.vpn.action.DISCONNECT"

        /** Silent connect from the Quick Settings tile: no activity is opened. */
        const val ACTION_QUICK_CONNECT = "com.tahmidx.vpn.action.QUICK_CONNECT"

        /** Re-applies DNS / split-tunnelling policy with a controlled reconnect. */
        const val ACTION_RECONNECT = "com.tahmidx.vpn.action.RECONNECT"

        /** Refreshes the cached Always-on / lockdown flags without connecting. */
        const val ACTION_SYNC_STATE = "com.tahmidx.vpn.action.SYNC_STATE"

        private const val TAG = "TahmidxVpnService"
        private const val CHANNEL_ID = "vpn_service"
        private const val NOTIFICATION_ID = 2601
        private const val NETWORK_RECONNECT_DEBOUNCE_MS = 1_500L
        private const val SPEED_INTERVAL_SECONDS = 2L
        private const val USAGE_FLUSH_EVERY_TICKS = 3
    }
}
