package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.VpnConnectionManager
import com.tahmidx.vpn.vpn.VpnConnectionState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class VpnConnectionManagerTest {
    @Test
    fun pending_profile_is_consumed_exactly_once() {
        val profile = "client\ndev tun\n".toCharArray()
        VpnConnectionManager.setPendingProfile(profile)

        assertSame(profile, VpnConnectionManager.consumePendingProfile())
        assertNull(VpnConnectionManager.consumePendingProfile())
    }

    @Test
    fun clearing_a_pending_profile_wipes_the_buffer() {
        val profile = "secret-profile".toCharArray()
        VpnConnectionManager.setPendingProfile(profile)
        VpnConnectionManager.clearPendingProfile()

        assertArrayEquals(CharArray(profile.size), profile)
        assertNull(VpnConnectionManager.consumePendingProfile())
    }

    @Test
    fun connected_server_is_kept_until_the_tunnel_is_gone() {
        VpnConnectionManager.markConnectionTarget(42L)
        VpnConnectionManager.beginConnecting()
        VpnConnectionManager.post(VpnConnectionState.Connected)
        assertEquals(42L, VpnConnectionManager.connectedServerId.value)

        VpnConnectionManager.post(VpnConnectionState.Disconnected)
        assertNull(VpnConnectionManager.connectedServerId.value)
    }
}
