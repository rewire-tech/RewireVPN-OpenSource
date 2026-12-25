package com.tahmidx.vpn

import com.tahmidx.vpn.privacy.DnsCatalog
import com.tahmidx.vpn.privacy.DnsMode
import com.tahmidx.vpn.privacy.DnsValidation
import com.tahmidx.vpn.privacy.KillSwitch
import com.tahmidx.vpn.privacy.KillSwitchStatus
import com.tahmidx.vpn.privacy.PrivacyPolicy
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.privacy.SplitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyPolicyTest {
    @Test
    fun `automatic dns keeps server resolvers when ad blocking is off`() {
        val resolved = PrivacyPolicy.resolveDns(PrivacyPreferences())
        assertTrue(resolved.servers.isEmpty())
        assertFalse(resolved.adBlockingActive)
        assertFalse(resolved.conflict)
    }

    @Test
    fun `ad blocking uses the filtering resolver`() {
        val resolved = PrivacyPolicy.resolveDns(PrivacyPreferences(adBlocking = true))
        assertEquals(DnsCatalog.ADGUARD.servers, resolved.servers)
        assertTrue(resolved.filtering)
        assertTrue(resolved.adBlockingActive)
    }

    @Test
    fun `a non-filtering provider is reported as a conflict, never overridden`() {
        val resolver = DnsCatalog.byId("cloudflare")
        val resolved = PrivacyPolicy.resolveDns(
            PrivacyPreferences(
                adBlocking = true,
                dnsMode = DnsMode.PROVIDER,
                dnsProviderId = resolver.id,
            ),
        )
        assertEquals(resolver.servers, resolved.servers)
        assertFalse(resolved.adBlockingActive)
        assertTrue(resolved.conflict)
    }

    @Test
    fun `a filtering provider keeps its own profile when ad blocking is on`() {
        val family = DnsCatalog.byId("adguard-family")
        val resolved = PrivacyPolicy.resolveDns(
            PrivacyPreferences(adBlocking = true, dnsMode = DnsMode.PROVIDER, dnsProviderId = family.id),
        )
        assertEquals(family.servers, resolved.servers)
        assertTrue(resolved.adBlockingActive)
        assertFalse(resolved.conflict)
    }

    @Test
    fun `custom dns with ad blocking is a conflict`() {
        val resolved = PrivacyPolicy.resolveDns(
            PrivacyPreferences(
                adBlocking = true,
                dnsMode = DnsMode.CUSTOM,
                customDnsServers = listOf("1.1.1.1"),
            ),
        )
        assertEquals(listOf("1.1.1.1"), resolved.servers)
        assertTrue(resolved.conflict)
        assertFalse(resolved.adBlockingActive)
    }

    @Test
    fun `custom dns validation accepts ipv4 and ipv6 only`() {
        assertTrue(DnsValidation.parse("1.1.1.1, 2606:4700:4700::1111").isSuccess)
        assertTrue(DnsValidation.parse("1.1.1.1 https://dns.example/dns-query").isFailure)
        assertTrue(DnsValidation.parse("dns.example.com").isFailure)
        assertTrue(DnsValidation.parse("1.1.1.1, 1.0.0.1, 8.8.8.8, 8.8.4.4, 9.9.9.9").isFailure)
        assertTrue(DnsValidation.parse("").isFailure)
    }

    @Test
    fun `kill switch reflects the real system combination`() {
        assertEquals(KillSwitchStatus.OFF, KillSwitch.evaluate(null, false, "com.tahmidx.vpn"))
        assertEquals(KillSwitchStatus.OFF, KillSwitch.evaluate("", true, "com.tahmidx.vpn"))
        assertEquals(
            KillSwitchStatus.SETUP_REQUIRED,
            KillSwitch.evaluate("com.tahmidx.vpn", false, "com.tahmidx.vpn"),
        )
        assertEquals(
            KillSwitchStatus.SETUP_REQUIRED,
            KillSwitch.evaluate("com.other.vpn", true, "com.tahmidx.vpn"),
        )
        assertEquals(
            KillSwitchStatus.ACTIVE,
            KillSwitch.evaluate("com.tahmidx.vpn", true, "com.tahmidx.vpn"),
        )
    }

    @Test
    fun `an empty exclude selection behaves as all apps`() {
        assertEquals(SplitMode.ALL, PrivacyPreferences(splitMode = SplitMode.EXCLUDE).effectiveSplitMode)
        assertTrue(PrivacyPreferences(splitMode = SplitMode.EXCLUDE).splitPolicyValid)
        assertEquals(
            SplitMode.EXCLUDE,
            PrivacyPreferences(splitMode = SplitMode.EXCLUDE, splitPackages = setOf("com.example")).effectiveSplitMode,
        )
    }

    @Test
    fun `an empty only selection is invalid and never becomes all apps`() {
        val only = PrivacyPreferences(splitMode = SplitMode.ONLY)
        assertEquals(SplitMode.ONLY, only.effectiveSplitMode)
        assertFalse(only.splitPolicyValid)
        assertTrue(PrivacyPreferences(splitMode = SplitMode.ONLY, splitPackages = setOf("com.example")).splitPolicyValid)
    }

    @Test
    fun `policy fingerprint changes when split or dns changes`() {        val base = PrivacyPreferences()
        assertNotNull(base.fingerprint())
        assertFalse(base.fingerprint() == base.copy(splitMode = SplitMode.EXCLUDE).fingerprint())
        assertFalse(base.fingerprint() == base.copy(adBlocking = true).fingerprint())
        assertFalse(base.fingerprint() == base.copy(dnsProviderId = "google").fingerprint())
    }

    @Test
    fun `dns catalog entries are valid and unique`() {
        val ids = DnsCatalog.providers.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        DnsCatalog.providers.forEach { provider ->
            assertTrue(provider.servers.isNotEmpty())
            provider.servers.forEach { server ->
                assertTrue("${provider.id}: $server", DnsValidation.isIpv4(server) || DnsValidation.isIpv6(server))
            }
        }
    }

    @Test
    fun `search matches provider and profile`() {
        assertTrue(DnsCatalog.search("adguard").isNotEmpty())
        assertTrue(DnsCatalog.search("family").isNotEmpty())
        assertTrue(DnsCatalog.search("nothing-here").isEmpty())
        assertNull(DnsCatalog.providers.firstOrNull { it.id == "nextdns" })
    }
}
