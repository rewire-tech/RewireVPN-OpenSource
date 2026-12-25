package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.TunConfigValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TunConfigValidationTest {
    @Test
    fun ipv4_addresses_are_validated_numerically() {
        assertTrue(TunConfigValidation.isIpv4("10.8.0.2"))
        assertTrue(TunConfigValidation.isIpv4("0.0.0.0"))
        assertFalse(TunConfigValidation.isIpv4("10.8.0.256"))
        assertFalse(TunConfigValidation.isIpv4("vpn.example.test"))
    }

    @Test
    fun ipv6_addresses_are_validated_without_dns_lookup() {
        assertTrue(TunConfigValidation.isIpv6("2001:db8::1"))
        assertTrue(TunConfigValidation.isIpv6("::"))
        assertFalse(TunConfigValidation.isIpv6("2001:db8::zz"))
        assertFalse(TunConfigValidation.isIpv6("10.8.0.2"))
    }

    @Test
    fun address_prefixes_must_match_the_family() {
        assertTrue(TunConfigValidation.isValidAddress("10.8.0.2", 24, ipv6 = false))
        assertFalse(TunConfigValidation.isValidAddress("10.8.0.2", 33, ipv6 = false))
        assertTrue(TunConfigValidation.isValidAddress("2001:db8::1", 64, ipv6 = true))
        assertFalse(TunConfigValidation.isValidAddress("2001:db8::1", 129, ipv6 = true))
    }

    @Test
    fun mtu_is_clamped_to_a_safe_range() {
        assertTrue(TunConfigValidation.isValidMtu(1280))
        assertTrue(TunConfigValidation.isValidMtu(1500))
        assertFalse(TunConfigValidation.isValidMtu(1279))
        assertFalse(TunConfigValidation.isValidMtu(9001))
    }

    @Test
    fun session_name_is_bounded_and_has_a_fallback() {
        assertEquals("Rewire VPN", TunConfigValidation.sanitizeSessionName("   "))
        assertEquals("Dhaka 1", TunConfigValidation.sanitizeSessionName("  Dhaka 1  "))
        assertEquals(80, TunConfigValidation.sanitizeSessionName("x".repeat(200)).length)
    }

    @Test
    fun dns_servers_must_be_numeric_addresses() {
        assertTrue(TunConfigValidation.isValidDnsServer("1.1.1.1"))
        assertTrue(TunConfigValidation.isValidDnsServer("2606:4700:4700::1111"))
        assertFalse(TunConfigValidation.isValidDnsServer("dns.example.test"))
    }
}
