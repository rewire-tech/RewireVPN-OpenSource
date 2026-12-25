package com.tahmidx.vpn

import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.Country
import com.tahmidx.vpn.data.ServerAvailability
import com.tahmidx.vpn.ui.screens.LocationListLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class LocationListLogicTest {
    private val india = Country(1, "India", "IN", 1)
    private val singapore = Country(2, "Singapore", "SG", 2)
    private val mumbai = server(10, india, "Mumbai")
    private val chennai = server(11, india, "Chennai-premium")
    private val singaporeOne = server(20, singapore, "Singapore 1")

    private fun server(id: Long, country: Country, name: String) = CatalogServer(
        id = id,
        country = country,
        name = name,
        protocol = "udp",
        description = null,
        displayOrder = id.toInt(),
        availability = ServerAvailability.Available,
        connectionAvailable = true,
    )

    private val grouped = mapOf(
        india.id to listOf(mumbai, chennai),
        singapore.id to listOf(singaporeOne),
    )

    @Test
    fun `all countries are shown without favorites filter`() {
        val result = LocationListLogic.visibleCountries(listOf(singapore, india), grouped, "", false, emptySet())
        assertEquals(listOf("India", "Singapore"), result.map { it.first.name })
        assertEquals(2, result.first().second.size)
    }

    @Test
    fun `favorites filter shows only favorites and hides countries without favorites`() {
        val result = LocationListLogic.visibleCountries(
            countries = listOf(india, singapore),
            serversByCountry = grouped,
            query = "",
            favoritesOnly = true,
            favoriteIds = setOf(chennai.id),
        )
        assertEquals(1, result.size)
        assertEquals("India", result.single().first.name)
        assertEquals(listOf("Chennai-premium"), result.single().second.map { it.name })
    }

    @Test
    fun `search matches server names as well as countries`() {
        val byServer = LocationListLogic.visibleCountries(
            listOf(india, singapore), grouped, "Chennai", false, emptySet(),
        )
        assertEquals(1, byServer.size)
        assertEquals("India", byServer.single().first.name)
        assertEquals(listOf("Chennai-premium"), byServer.single().second.map { it.name })

        val byCountry = LocationListLogic.visibleCountries(
            listOf(india, singapore), grouped, "Sing", false, emptySet(),
        )
        assertEquals("Singapore", byCountry.single().first.name)
        assertEquals(1, byCountry.single().second.size)
    }

    @Test
    fun `missing favorites are counted against loaded servers`() {
        assertEquals(0, LocationListLogic.missingFavoriteCount(setOf(10L, 11L), listOf(mumbai, chennai)))
        assertEquals(2, LocationListLogic.missingFavoriteCount(setOf(10L, 98L, 99L), listOf(mumbai, chennai)))
        assertEquals(0, LocationListLogic.missingFavoriteCount(emptySet(), listOf(mumbai)))
    }
}
