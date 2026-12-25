package com.tahmidx.vpn.vpn

import android.net.VpnService
import android.os.Build
import com.tahmidx.vpn.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Production OpenVPN 3 Core engine.
 *
 * The native worker performs the blocking OpenVPN connect and reports typed
 * events only. `Connected` is never set from a button or a timer: it requires
 * the native `CONNECTED` event.
 *
 * Lifecycle guarantees:
 * - one native handle per instance, released exactly once (`stopAndDestroy`
 *   and `destroy` are both guarded by [destroyed]);
 * - core reconnect events are bounded by [budget], so a dead network ends in an
 *   error the user can act on instead of an endless "Connecting" state;
 * - [reconnectNow] asks the core to cycle its transport when the underlying
 *   network changes, without holding the profile again.
 */
internal class OpenVpn3Engine(
    service: VpnService,
    private val budget: ReconnectBudget = ReconnectBudget(),
    private val onState: (VpnConnectionState) -> Unit,
) : VpnEngine {
    private val mutableState = MutableStateFlow<VpnConnectionState>(VpnConnectionState.Idle)
    override val state: StateFlow<VpnConnectionState> = mutableState.asStateFlow()

    private val executor = Executors.newSingleThreadExecutor()
    private val bridge = OpenVpn3TunnelBridge(service) { name, _, error, fatal ->
        handleNativeEvent(name, error, fatal)
    }

    private val destroyed = AtomicBoolean(false)

    @Volatile
    private var terminal = false

    @Volatile
    private var handle: Long = 0L

    override suspend fun connect(profile: CharArray): VpnEngineResult {
        if (handle != 0L) {
            profile.fill('\u0000')
            return VpnEngineResult.Unavailable("A VPN connection attempt is already running.")
        }
        if (destroyed.get()) {
            profile.fill('\u0000')
            return VpnEngineResult.Unavailable("The VPN engine has already been released.")
        }
        if (!Build.SUPPORTED_ABIS.contains("arm64-v8a") &&
            !Build.SUPPORTED_ABIS.contains("armeabi-v7a")
        ) {
            profile.fill('\u0000')
            return fail("This build supports ARM32 and ARM64 devices only.")
        }

        val bytes = runCatching {
            OpenVpnProfileCompat.normalize(String(profile)).toByteArray(Charsets.UTF_8)
        }.getOrElse {
            profile.fill('\u0000')
            return fail("The VPN profile could not be read.")
        }
        profile.fill('\u0000')

        if (bytes.isEmpty()) {
            return fail("The VPN profile is empty.")
        }

        val created = runCatching { OpenVpn3Native.nativeCreate(bridge, bytes, BuildConfig.DEBUG) }
            .getOrElse {
                bytes.fill(0)
                return fail("The native VPN engine is unavailable on this device.")
            }
        bytes.fill(0)

        if (created <= 0L) {
            return fail("The native VPN engine could not create a session.")
        }

        handle = created
        setState(VpnConnectionState.Connecting)

        val queued = runCatching {
            executor.execute {
                val result = runCatching { OpenVpn3Native.nativeStart(created) }.getOrElse { -99 }
                if (result != 0) {
                    handleNativeEvent("CONNECT_ERROR", true, true)
                }
            }
        }.isSuccess
        if (!queued) {
            // Released while the session was being prepared.
            destroy()
            return VpnEngineResult.Unavailable("The VPN engine has already been released.")
        }
        return VpnEngineResult.Started
    }

    override suspend fun disconnect() {
        val current = handle
        if (current == 0L) {
            setState(VpnConnectionState.Disconnected)
            return
        }
        setState(VpnConnectionState.Disconnecting)
        runCatching { OpenVpn3Native.nativeStop(current) }
    }

    /**
     * Asks the core to cycle the transport, which re-resolves the remote and
     * re-creates a protected socket on the current default network.
     */
    fun reconnectNow(): Boolean {
        if (terminal || destroyed.get()) return false
        val current = handle
        if (current == 0L) return false
        return runCatching { OpenVpn3Native.nativeReconnect(current, 0) == 0 }.getOrDefault(false)
    }

    /**
     * Blocking teardown for the service worker thread: stops the worker and
     * releases the native handle exactly once.
     */
    suspend fun stopAndDestroy() {
        if (!destroyed.compareAndSet(false, true)) return
        terminal = true
        val current = handle
        handle = 0L
        if (current != 0L) {
            withContext(Dispatchers.IO) {
                runCatching { OpenVpn3Native.nativeStop(current) }
                runCatching { OpenVpn3Native.nativeDestroy(current) }
            }
        }
        executor.shutdown()
    }

    /** Non-blocking teardown, safe to call from the main thread. */
    fun destroy() {
        if (!destroyed.compareAndSet(false, true)) return
        terminal = true
        val current = handle
        handle = 0L
        if (current != 0L) {
            runCatching {
                executor.execute {
                    runCatching {
                        OpenVpn3Native.nativeStop(current)
                        OpenVpn3Native.nativeDestroy(current)
                    }
                }
            }
        }
        executor.shutdown()
    }

    private fun handleNativeEvent(name: String, error: Boolean, fatal: Boolean) {
        if (terminal) return
        when (name) {
            "CONNECTED" -> {
                budget.reset()
                setState(VpnConnectionState.Connected)
            }
            "RECONNECTING" -> {
                if (budget.onReconnectAttempt()) {
                    setState(VpnConnectionState.Reconnecting(budget.attemptCount))
                } else {
                    fail("The VPN server could not be reached. Try connecting again.")
                }
            }
            "DISCONNECTED" -> {
                if (mutableState.value !is VpnConnectionState.Error) {
                    setState(VpnConnectionState.Disconnected)
                }
            }
            "CONFIG_ERROR" -> fail("The VPN profile was rejected by the engine.")
            "CONNECT_ERROR" -> fail("Could not establish the VPN connection.")
            "AUTH_FAILED" -> fail("VPN authentication failed.")
            "TLS_ERROR" -> fail("Secure connection to the VPN server failed.")
            "TUN_SETUP_FAILED" -> fail("The Android VPN interface could not be created.")
            else -> if (fatal || error) fail("The VPN engine reported an error.")
        }
    }

    private fun fail(message: String): VpnEngineResult.Unavailable {
        terminal = true
        val current = handle
        if (current != 0L) runCatching { OpenVpn3Native.nativeStop(current) }
        setState(VpnConnectionState.Error(message))
        return VpnEngineResult.Unavailable(message)
    }

    private fun setState(next: VpnConnectionState) {
        mutableState.value = next
        onState(next)
    }
}
