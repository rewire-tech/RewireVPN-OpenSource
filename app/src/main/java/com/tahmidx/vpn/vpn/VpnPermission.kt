package com.tahmidx.vpn.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService

sealed interface VpnPermissionState {
    data object Idle : VpnPermissionState
    data object AwaitingUserConsent : VpnPermissionState
    data object Granted : VpnPermissionState
    data object Denied : VpnPermissionState
}

/** Pure state machine so permission-result behavior is deterministic in unit tests. */
class VpnPermissionController {
    var state: VpnPermissionState = VpnPermissionState.Idle
        private set

    fun onExplicitConnectRequested(alreadyPrepared: Boolean): VpnPermissionState {
        state = if (alreadyPrepared) VpnPermissionState.Granted else VpnPermissionState.AwaitingUserConsent
        return state
    }

    fun onConsentResult(granted: Boolean): VpnPermissionState {
        state = if (granted) VpnPermissionState.Granted else VpnPermissionState.Denied
        return state
    }

    fun cancel(): VpnPermissionState {
        state = VpnPermissionState.Idle
        return state
    }
}

/**
 * Android framework boundary. Call [requestFromExplicitAction] only from a
 * deliberate Connect action; it never runs during app startup or profile preparation.
 */
class AndroidVpnPermissionRequester(
    private val context: Context,
    private val controller: VpnPermissionController,
) {
    fun requestFromExplicitAction(): Intent? {
        val consentIntent = VpnService.prepare(context)
        controller.onExplicitConnectRequested(alreadyPrepared = consentIntent == null)
        return consentIntent
    }
}
