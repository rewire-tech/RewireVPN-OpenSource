package com.tahmidx.vpn

import com.tahmidx.vpn.quicksettings.QuickTileState
import com.tahmidx.vpn.vpn.VpnConnectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickTileStateTest {
    @Test
    fun `active tunnel states light the tile`() {
        assertTrue(QuickTileState.isActive(VpnConnectionState.Connected))
        assertTrue(QuickTileState.isActive(VpnConnectionState.Connecting))
        assertTrue(QuickTileState.isActive(VpnConnectionState.Reconnecting(1)))
        assertTrue(QuickTileState.isActive(VpnConnectionState.Preparing))
    }

    @Test
    fun `inactive and error states stay off`() {
        assertFalse(QuickTileState.isActive(VpnConnectionState.Idle))
        assertFalse(QuickTileState.isActive(VpnConnectionState.Disconnected))
        assertFalse(QuickTileState.isActive(VpnConnectionState.Error("offline")))
    }

    @Test
    fun `tile subtitles reflect transitions`() {
        assertEquals("Connected", QuickTileState.subtitle(VpnConnectionState.Connected))
        assertEquals("Connecting…", QuickTileState.subtitle(VpnConnectionState.Connecting))
        assertEquals("Reconnecting…", QuickTileState.subtitle(VpnConnectionState.Reconnecting(2)))
        assertEquals("Preparing…", QuickTileState.subtitle(VpnConnectionState.Preparing))
        assertEquals("Disconnecting…", QuickTileState.subtitle(VpnConnectionState.Disconnecting))
        assertEquals("Tap to retry", QuickTileState.subtitle(VpnConnectionState.Error("offline")))
        assertEquals("Tap to connect", QuickTileState.subtitle(VpnConnectionState.Disconnected))
    }
}
