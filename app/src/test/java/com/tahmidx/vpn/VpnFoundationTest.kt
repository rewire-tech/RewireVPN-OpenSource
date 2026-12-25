package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.OpenVpn3EngineFoundation
import com.tahmidx.vpn.vpn.VpnConnectionState
import com.tahmidx.vpn.vpn.VpnEngineResult
import com.tahmidx.vpn.vpn.VpnPermissionController
import com.tahmidx.vpn.vpn.VpnPermissionState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnFoundationTest {
    @Test fun permission_is_not_granted_until_an_explicit_request_or_system_consent() {
        val controller = VpnPermissionController()

        assertEquals(VpnPermissionState.Idle, controller.state)
        assertEquals(VpnPermissionState.AwaitingUserConsent, controller.onExplicitConnectRequested(alreadyPrepared = false))
        assertEquals(VpnPermissionState.Granted, controller.onConsentResult(granted = true))
    }

    @Test fun denied_or_cancelled_permission_never_leaves_a_granted_state() {
        val controller = VpnPermissionController()

        controller.onExplicitConnectRequested(alreadyPrepared = false)
        assertEquals(VpnPermissionState.Denied, controller.onConsentResult(granted = false))
        assertEquals(VpnPermissionState.Idle, controller.cancel())
    }

    @Test fun already_prepared_permission_can_continue_only_after_explicit_connect_action() {
        val controller = VpnPermissionController()

        assertEquals(VpnPermissionState.Granted, controller.onExplicitConnectRequested(alreadyPrepared = true))
    }

    @Test fun engine_foundation_rejects_connection_without_claiming_a_tunnel_and_erases_buffer() = runTest {
        val engine = OpenVpn3EngineFoundation()
        val profile = "client\nremote vpn.example.test 1194".toCharArray()

        val result = engine.connect(profile)

        assertTrue(result is VpnEngineResult.Unavailable)
        assertTrue(engine.state.value is VpnConnectionState.Error)
        assertTrue(profile.all { it == '\u0000' })
    }

    @Test fun engine_cancellation_returns_to_idle() = runTest {
        val engine = OpenVpn3EngineFoundation()
        engine.connect(charArrayOf('x'))

        engine.disconnect()

        assertEquals(VpnConnectionState.Idle, engine.state.value)
    }
}
