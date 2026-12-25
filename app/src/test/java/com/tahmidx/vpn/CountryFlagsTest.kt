package com.tahmidx.vpn

import com.tahmidx.vpn.ui.components.CountryFlags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CountryFlagsTest {

    @Test
    fun `two letter codes become regional indicator flags`() {
        assertEquals("\uD83C\uDDE7\uD83C\uDDE9", CountryFlags.emoji("BD"))
        assertEquals("\uD83C\uDDF8\uD83C\uDDEC", CountryFlags.emoji("sg"))
        assertEquals("\uD83C\uDDFA\uD83C\uDDF8", CountryFlags.emoji(" US "))
    }

    @Test
    fun `invalid codes fall back to null`() {
        assertNull(CountryFlags.emoji(""))
        assertNull(CountryFlags.emoji("B"))
        assertNull(CountryFlags.emoji("USA"))
        assertNull(CountryFlags.emoji("1D"))
        assertNull(CountryFlags.emoji("B!"))
    }
}
