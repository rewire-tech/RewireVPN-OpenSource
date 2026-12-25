package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.ServerSwitchAction
import com.tahmidx.vpn.vpn.ServerSwitchPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerSwitchPolicyTest {
    @Test
    fun `no pending target waits`() {
        assertEquals(ServerSwitchAction.Wait, decide(target = null))
    }

    @Test
    fun `profile must be ready`() {
        assertEquals(ServerSwitchAction.Wait, decide(profileReady = false))
    }

    @Test
    fun `connected to another server disconnects first`() {
        assertEquals(
            ServerSwitchAction.Disconnect,
            decide(busy = true, activeServerId = 1L),
        )
    }

    @Test
    fun `disconnecting waits for the old tunnel to terminate`() {
        assertEquals(
            ServerSwitchAction.Wait,
            decide(disconnecting = true),
        )
    }

    @Test
    fun `ready target connects after the old tunnel is gone`() {
        assertEquals(
            ServerSwitchAction.Connect,
            decide(busy = false, activeServerId = null),
        )
    }

    @Test
    fun `already connected to the target clears the switch`() {
        assertEquals(
            ServerSwitchAction.Clear,
            decide(busy = true, activeServerId = 2L),
        )
    }

    private fun decide(
        target: Long? = 2L,
        selected: Long? = 2L,
        profileReady: Boolean = true,
        activeServerId: Long? = 1L,
        busy: Boolean = false,
        disconnecting: Boolean = false,
    ) = ServerSwitchPolicy.decide(
        targetServerId = target,
        selectedServerId = selected,
        profileReady = profileReady,
        activeServerId = activeServerId,
        busy = busy,
        disconnecting = disconnecting,
    )
}
