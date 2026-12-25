package com.tahmidx.vpn.vpn

import android.os.SystemClock
import com.tahmidx.vpn.privacy.SystemVpnState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide connection state and the one-shot profile handoff used between
 * the UI and [TahmidxVpnService].
 *
 * The profile is kept only in memory, consumed exactly once by the service and
 * wiped immediately. It is never written to DataStore, logged or put in an
 * Intent.
 */
object VpnConnectionManager {
    private val mutableState = MutableStateFlow<VpnConnectionState>(VpnConnectionState.Idle)
    val state: StateFlow<VpnConnectionState> = mutableState.asStateFlow()

    private val mutableConnectedServerId = MutableStateFlow<Long?>(null)
    val connectedServerId: StateFlow<Long?> = mutableConnectedServerId.asStateFlow()

    /** Monotonic timestamp of the active connected session; survives UI restarts. */
    private val mutableConnectedSinceElapsed = MutableStateFlow<Long?>(null)
    val connectedSinceElapsed: StateFlow<Long?> = mutableConnectedSinceElapsed.asStateFlow()

    /** Session byte totals accumulated by the service from post-baseline deltas. */
    private val mutableSessionTraffic = MutableStateFlow(SessionTrafficTotals(0L, 0L))
    val sessionTraffic: StateFlow<SessionTrafficTotals> = mutableSessionTraffic.asStateFlow()

    fun updateSessionTraffic(rxBytes: Long, txBytes: Long) {
        mutableSessionTraffic.value = SessionTrafficTotals(
            rxBytes = rxBytes.coerceAtLeast(0L),
            txBytes = txBytes.coerceAtLeast(0L),
        )
    }

    private fun clearSessionTraffic() {
        mutableSessionTraffic.value = SessionTrafficTotals(0L, 0L)
    }

    /** Real Always-on / lockdown flags reported by the running VpnService. */
    private val mutableSystemVpnState = MutableStateFlow<SystemVpnState?>(null)
    val systemVpnState: StateFlow<SystemVpnState?> = mutableSystemVpnState.asStateFlow()

    fun updateSystemVpnState(state: SystemVpnState) { mutableSystemVpnState.value = state }

    fun clearSystemVpnState() { mutableSystemVpnState.value = null }

    @Volatile
    private var pendingProfile: CharArray? = null

    /** Records the server targeted by the current connection attempt. */
    fun markConnectionTarget(serverId: Long) {
        mutableConnectedServerId.value = serverId
    }

    fun clearConnectionTarget() {
        mutableConnectedServerId.value = null
    }

    /** Marks the UI busy before the foreground service reports its first event. */
    fun beginConnecting() {
        mutableConnectedSinceElapsed.value = null
        clearSessionTraffic()
        mutableState.value = VpnConnectionState.Connecting
    }

    fun setPendingProfile(profile: CharArray) {
        clearPendingProfile()
        pendingProfile = profile
    }

    internal fun consumePendingProfile(): CharArray? {
        val profile = pendingProfile
        pendingProfile = null
        return profile
    }

    fun clearPendingProfile() {
        pendingProfile?.fill('\u0000')
        pendingProfile = null
    }

    fun reportError(message: String) {
        clearConnectionTarget()
        mutableConnectedSinceElapsed.value = null
        clearSessionTraffic()
        mutableState.value = VpnConnectionState.Error(message)
    }

    private fun monotonicNow(): Long =
        runCatching { SystemClock.elapsedRealtime() }.getOrElse { System.nanoTime() / 1_000_000L }

    internal fun post(state: VpnConnectionState) {
        mutableState.value = state
        when (state) {
            is VpnConnectionState.Connected -> {
                if (mutableConnectedSinceElapsed.value == null) {
                    mutableConnectedSinceElapsed.value = monotonicNow()
                }
            }
            is VpnConnectionState.Idle -> {
                clearConnectionTarget()
                mutableConnectedSinceElapsed.value = null
                clearSessionTraffic()
            }
            is VpnConnectionState.Disconnected -> {
                clearConnectionTarget()
                mutableConnectedSinceElapsed.value = null
                clearSessionTraffic()
            }
            is VpnConnectionState.Error -> {
                clearConnectionTarget()
                mutableConnectedSinceElapsed.value = null
                clearSessionTraffic()
            }
            is VpnConnectionState.Connecting -> {
                mutableConnectedSinceElapsed.value = null
            }
            else -> Unit
        }
    }
}
