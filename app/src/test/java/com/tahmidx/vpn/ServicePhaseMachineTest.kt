package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.ServicePhase
import com.tahmidx.vpn.vpn.ServicePhaseMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServicePhaseMachineTest {

    @Test
    fun `connect is accepted only from idle`() {
        val machine = ServicePhaseMachine()
        assertTrue(machine.requestConnect())
        assertEquals(ServicePhase.Connecting, machine.phase)
        // A second tap while connecting must not start another worker.
        assertFalse(machine.requestConnect())
        assertEquals(ServicePhase.Connecting, machine.phase)
    }

    @Test
    fun `disconnect is rejected when idle and accepted while connected`() {
        val machine = ServicePhaseMachine()
        assertFalse(machine.requestDisconnect())

        assertTrue(machine.requestConnect())
        machine.onConnected()
        assertEquals(ServicePhase.Connected, machine.phase)

        assertTrue(machine.requestDisconnect())
        assertEquals(ServicePhase.Disconnecting, machine.phase)
        // Repeated disconnects are ignored.
        assertFalse(machine.requestDisconnect())
    }

    @Test
    fun `connect during a teardown is ignored`() {
        val machine = ServicePhaseMachine()
        assertTrue(machine.requestConnect())
        machine.onConnected()
        assertTrue(machine.requestDisconnect())

        assertFalse(machine.requestConnect())
        assertEquals(ServicePhase.Disconnecting, machine.phase)
    }

    @Test
    fun `connected event is ignored unless connecting`() {
        val machine = ServicePhaseMachine()
        machine.onConnected()
        assertEquals(ServicePhase.Idle, machine.phase)

        assertTrue(machine.requestConnect())
        machine.onConnected()
        assertEquals(ServicePhase.Connected, machine.phase)

        // A late duplicate event must not change a finished session.
        machine.onFinished()
        machine.onConnected()
        assertEquals(ServicePhase.Idle, machine.phase)
    }

    @Test
    fun `finished returns to idle so a retry is allowed`() {
        val machine = ServicePhaseMachine()
        assertTrue(machine.requestConnect())
        machine.onFinished()
        assertEquals(ServicePhase.Idle, machine.phase)
        assertTrue(machine.requestConnect())
    }

    @Test
    fun `disconnect is accepted while still connecting`() {
        val machine = ServicePhaseMachine()
        assertTrue(machine.requestConnect())
        assertTrue(machine.requestDisconnect())
        assertEquals(ServicePhase.Disconnecting, machine.phase)
    }
}
