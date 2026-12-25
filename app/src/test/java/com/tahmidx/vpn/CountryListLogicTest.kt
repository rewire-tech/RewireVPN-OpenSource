package com.tahmidx.vpn

import com.tahmidx.vpn.data.Country
import com.tahmidx.vpn.ui.screens.CountryListLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountryListLogicTest {
    private val countries = listOf(
        Country(1, "United States", "US", 0),
        Country(2, "Singapore", "SG", 1),
        Country(3, "India", "IN", 2),
    )

    @Test
    fun `country search is case insensitive`() {
        assertEquals(
            listOf("Singapore"),
            CountryListLogic.filter(countries, "sing").map { it.name },
        )
        assertEquals(
            listOf("United States"),
            CountryListLogic.filter(countries, "STATES").map { it.name },
        )
    }

    @Test
    fun `blank search keeps every country`() {
        assertEquals(countries, CountryListLogic.filter(countries, "   "))
    }

    @Test
    fun `accordion starts collapsed and toggles one country`() {
        var expanded = longArrayOf()
        assertFalse(CountryListLogic.isExpanded(expanded, 2))

        expanded = CountryListLogic.toggle(expanded, 2)
        assertTrue(CountryListLogic.isExpanded(expanded, 2))
        assertFalse(CountryListLogic.isExpanded(expanded, 1))

        expanded = CountryListLogic.toggle(expanded, 2)
        assertFalse(CountryListLogic.isExpanded(expanded, 2))
    }
}
