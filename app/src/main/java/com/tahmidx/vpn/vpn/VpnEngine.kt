package com.tahmidx.vpn.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface VpnConnectionState {
    data object Idle : VpnConnectionState
    data object Preparing : VpnConnectionState
    data object Connecting : VpnConnectionState

    /** The engine is retrying after a drop or an underlying network change. */
    data class Reconnecting(val attempt: Int) : VpnConnectionState

    data object Connected : VpnConnectionState
    data object Disconnecting : VpnConnectionState
    data object Disconnected : VpnConnectionState
    data class Error(val message: String) : VpnConnectionState
}

sealed interface VpnEngineResult {
    data object Started : VpnEngineResult
    data class Unavailable(val message: String) : VpnEngineResult
}

/**
 * Engine contract for the future native OpenVPN 3 bridge. Profile material is
 * supplied only at explicit connection time and must never be persisted or logged.
 */
interface VpnEngine {
    val state: StateFlow<VpnConnectionState>

    suspend fun connect(profile: CharArray): VpnEngineResult

    suspend fun disconnect()
}

/**
 * Step 26A foundation only. No native OpenVPN binary or JNI bridge is bundled,
 * so it deliberately cannot create a VPN interface or report Connected.
 */
class OpenVpn3EngineFoundation : VpnEngine {
    private val mutableState = MutableStateFlow<VpnConnectionState>(VpnConnectionState.Idle)
    override val state: StateFlow<VpnConnectionState> = mutableState.asStateFlow()

    override suspend fun connect(profile: CharArray): VpnEngineResult {
        profile.fill('\u0000')
        val message = "OpenVPN engine integration is not available yet."
        mutableState.value = VpnConnectionState.Error(message)
        return VpnEngineResult.Unavailable(message)
    }

    override suspend fun disconnect() {
        mutableState.value = VpnConnectionState.Idle
    }
}
