package com.tahmidx.vpn

import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.Country
import com.tahmidx.vpn.data.InMemoryServerPreferencesStore
import com.tahmidx.vpn.data.ServerAvailability
import com.tahmidx.vpn.data.ServerPreferencesState
import com.tahmidx.vpn.data.ServerSelectionMode
import com.tahmidx.vpn.vpn.AutoServerHealth
import com.tahmidx.vpn.vpn.AutoServerSelector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class AutoServerSelectorTest {
    private fun server(
        id: Long,
        availability: ServerAvailability = ServerAvailability.Available,
        available: Boolean = true,
        name: String = "Server $id",
    ) = CatalogServer(
        id = id,
        country = Country(id, "Country $id", "US", id.toInt()),
        name = name,
        protocol = "udp",
        description = null,
        displayOrder = id.toInt(),
        availability = availability,
        connectionAvailable = available,
    )

    @Test
    fun `eligibility excludes maintenance and unavailable servers`() {
        val eligible = server(1)
        val maintenance = server(2, availability = ServerAvailability.Maintenance, available = false)
        val unavailable = server(3, available = false)
        assertEquals(listOf(1L), AutoServerSelector.eligible(listOf(eligible, maintenance, unavailable)).map { it.id })
    }

    @Test
    fun `single eligible server is used even when it is the last connected server`() {
        val only = server(1)
        val chosen = AutoServerSelector.select(listOf(only), lastConnectedServerId = 1)
        assertEquals(1L, chosen?.id)
    }

    @Test
    fun `multiple eligible servers avoid immediate repetition`() {
        val servers = listOf(server(1), server(2), server(3))
        val random = Random(42)
        repeat(20) {
            val chosen = AutoServerSelector.select(servers, lastConnectedServerId = 1, random = random)
            assertNotNull(chosen)
            assertNotEquals(1L, chosen?.id)
        }
    }

    @Test
    fun `excluded servers are not chosen`() {
        val servers = listOf(server(1), server(2))
        val chosen = AutoServerSelector.select(
            candidates = servers,
            lastConnectedServerId = null,
            excludedIds = setOf(1),
            random = Random(1),
        )
        assertEquals(2L, chosen?.id)
    }

    @Test
    fun `empty eligible list returns null`() {
        assertNull(
            AutoServerSelector.select(
                candidates = listOf(server(1, availability = ServerAvailability.Maintenance, available = false)),
                lastConnectedServerId = null,
            ),
        )
    }

    @Test
    fun `recent failures are excluded until cooldown expires`() {
        var now = 1_000L
        val health = AutoServerHealth(nowMillis = { now }, cooldownMillis = 5_000L)
        val servers = listOf(server(1), server(2))
        health.markFailure(1)
        assertTrue(health.isTemporarilyExcluded(1))
        assertEquals(listOf(2L), health.healthy(servers).map { it.id })
        now += 5_000
        assertFalse(health.isTemporarilyExcluded(1))
        assertEquals(listOf(1L, 2L), health.healthy(servers).map { it.id }.sorted())
    }

    @Test
    fun `success clears a previous failure`() {
        val health = AutoServerHealth(nowMillis = { 0L })
        health.markFailure(7)
        assertTrue(health.isTemporarilyExcluded(7))
        health.markSuccess(7)
        assertFalse(health.isTemporarilyExcluded(7))
    }

    @Test
    fun `fresh install migrates to automatic and existing server migrates to manual`() = runTest {
        val fresh = InMemoryServerPreferencesStore()
        fresh.initialize(null)
        assertEquals(ServerSelectionMode.AUTO, fresh.state.first().effectiveMode)
        assertNull(fresh.state.first().manualServerId)

        val upgrade = InMemoryServerPreferencesStore()
        upgrade.initialize(42L)
        val migrated = upgrade.state.first()
        assertEquals(ServerSelectionMode.MANUAL, migrated.mode)
        assertEquals(42L, migrated.manualServerId)

        // A second initialization must not overwrite an existing preference.
        upgrade.setAutomatic()
        upgrade.initialize(42L)
        assertEquals(ServerSelectionMode.AUTO, upgrade.state.first().mode)
    }

    @Test
    fun `favorites persist and unrelated preferences are preserved during migration`() = runTest {
        val store = InMemoryServerPreferencesStore(
            ServerPreferencesState(favoriteServerIds = setOf(3L, 9L)),
        )
        store.setFavorite(4L, true)
        store.setFavorite(3L, false)
        store.initialize(12L)
        val state = store.state.first()
        assertEquals(setOf(9L, 4L), state.favoriteServerIds)
        assertEquals(ServerSelectionMode.MANUAL, state.mode)
        assertEquals(12L, state.manualServerId)
    }
}
