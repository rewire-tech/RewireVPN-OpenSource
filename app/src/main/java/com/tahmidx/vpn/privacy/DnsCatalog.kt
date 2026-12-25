package com.tahmidx.vpn.privacy

/**
 * DNS resolver catalogue.
 *
 * Only plain DNS over the encrypted OpenVPN tunnel is supported: Android's
 * VpnService.Builder configures resolver IPs, it does not terminate DoT/DoH.
 * Every address below is a documented public resolver endpoint; providers that
 * need an account/configuration ID (NextDNS) or that are not verifiable are not
 * listed. Rewire DNS (`dns.rewire.bd`) is intentionally absent until an IP
 * address and filtering capability are verified by the backend team.
 */
data class DnsProvider(
    val id: String,
    val provider: String,
    val profile: String,
    val servers: List<String>,
    val blocksAds: Boolean = false,
    val blocksMalware: Boolean = false,
    val familyFilter: Boolean = false,
) {
    val transports: String get() = "Plain DNS · inside VPN"
}

object DnsCatalog {
    val ADGUARD = DnsProvider(
        id = "adguard",
        provider = "AdGuard DNS",
        profile = "Ads & trackers",
        servers = listOf("94.140.14.14", "94.140.15.15", "2a10:50c0::ad1:ff", "2a10:50c0::ad2:ff"),
        blocksAds = true,
        blocksMalware = true,
    )

    private val ADGUARD_UNFILTERED = DnsProvider(
        id = "adguard-unfiltered",
        provider = "AdGuard DNS",
        profile = "Unfiltered",
        servers = listOf("94.140.14.140", "94.140.14.141", "2a10:50c0::1:ff", "2a10:50c0::2:ff"),
    )

    private val ADGUARD_FAMILY = DnsProvider(
        id = "adguard-family",
        provider = "AdGuard DNS",
        profile = "Family protection",
        servers = listOf("94.140.14.15", "94.140.15.16", "2a10:50c0::bad1:ff", "2a10:50c0::bad2:ff"),
        blocksAds = true,
        blocksMalware = true,
        familyFilter = true,
    )

    private val CLOUDFLARE = DnsProvider(
        id = "cloudflare",
        provider = "Cloudflare",
        profile = "1.1.1.1",
        servers = listOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001"),
    )

    private val CLOUDFLARE_MALWARE = DnsProvider(
        id = "cloudflare-malware",
        provider = "Cloudflare",
        profile = "Malware blocking",
        servers = listOf("1.1.1.2", "1.0.0.2", "2606:4700:4700::1112", "2606:4700:4700::1002"),
        blocksMalware = true,
    )

    private val CLOUDFLARE_FAMILY = DnsProvider(
        id = "cloudflare-family",
        provider = "Cloudflare",
        profile = "Family",
        servers = listOf("1.1.1.3", "1.0.0.3", "2606:4700:4700::1113", "2606:4700:4700::1003"),
        blocksMalware = true,
        familyFilter = true,
    )

    private val GOOGLE = DnsProvider(
        id = "google",
        provider = "Google",
        profile = "Public DNS",
        servers = listOf("8.8.8.8", "8.8.4.4", "2001:4860:4860::8888", "2001:4860:4860::8844"),
    )

    private val QUAD9 = DnsProvider(
        id = "quad9",
        provider = "Quad9",
        profile = "Secure",
        servers = listOf("9.9.9.9", "149.112.112.112", "2620:fe::fe", "2620:fe::9"),
        blocksMalware = true,
    )

    private val QUAD9_UNFILTERED = DnsProvider(
        id = "quad9-unfiltered",
        provider = "Quad9",
        profile = "Unfiltered",
        servers = listOf("9.9.9.10", "149.112.112.10", "2620:fe::10", "2620:fe::fe:10"),
    )

    private val CONTROL_D = DnsProvider(
        id = "controld",
        provider = "Control D",
        profile = "Free DNS",
        servers = listOf("76.76.2.0", "76.76.10.0", "2606:1a40::", "2606:1a40:1::"),
    )

    private val MULLVAD = DnsProvider(
        id = "mullvad",
        provider = "Mullvad",
        profile = "Public DNS",
        servers = listOf("194.242.2.2", "194.242.2.3", "2a07:e340::2", "2a07:e340::3"),
    )

    private val CLEANBROWSING_SECURITY = DnsProvider(
        id = "cleanbrowsing-security",
        provider = "CleanBrowsing",
        profile = "Security filter",
        servers = listOf("185.228.168.9", "185.228.169.9", "2a0d:2a00:1::2", "2a0d:2a00:2::2"),
        blocksMalware = true,
    )

    private val CLEANBROWSING_FAMILY = DnsProvider(
        id = "cleanbrowsing-family",
        provider = "CleanBrowsing",
        profile = "Family filter",
        servers = listOf("185.228.168.168", "185.228.169.168", "2a0d:2a00:1::", "2a0d:2a00:2::"),
        blocksMalware = true,
        familyFilter = true,
    )

    private val OPENDNS = DnsProvider(
        id = "opendns",
        provider = "OpenDNS",
        profile = "Standard",
        servers = listOf("208.67.222.222", "208.67.220.220", "2620:119:35::35", "2620:119:53::53"),
    )

    private val OPENDNS_FAMILY = DnsProvider(
        id = "opendns-family",
        provider = "OpenDNS",
        profile = "FamilyShield",
        servers = listOf("208.67.222.123", "208.67.220.123", "2620:119:35::123", "2620:119:53::123"),
        blocksMalware = true,
        familyFilter = true,
    )

    val providers: List<DnsProvider> = listOf(
        ADGUARD, ADGUARD_FAMILY, ADGUARD_UNFILTERED,
        CLOUDFLARE, CLOUDFLARE_MALWARE, CLOUDFLARE_FAMILY,
        GOOGLE, QUAD9, QUAD9_UNFILTERED,
        CONTROL_D, MULLVAD,
        CLEANBROWSING_SECURITY, CLEANBROWSING_FAMILY,
        OPENDNS, OPENDNS_FAMILY,
    )

    fun byId(id: String): DnsProvider = providers.firstOrNull { it.id == id } ?: ADGUARD

    fun search(query: String): List<DnsProvider> {
        val value = query.trim().lowercase()
        if (value.isEmpty()) return providers
        return providers.filter {
            it.provider.lowercase().contains(value) || it.profile.lowercase().contains(value)
        }
    }
}

/** The resolver actually applied to the tunnel and whether it filters ads. */
data class ResolvedDns(
    val servers: List<String>,
    val providerLabel: String,
    val filtering: Boolean,
    val adBlockingActive: Boolean,
    val conflict: Boolean,
    val custom: Boolean,
)

/** Thrown messages are shown verbatim; only plain IPv4/IPv6 is accepted. */
object DnsValidation {
    private val IPV4 = Regex("^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$")

    fun isIpv4(value: String) = IPV4.matches(value)

    fun isIpv6(value: String): Boolean {
        if (!value.contains(':') || value.contains('/')) return false
        if (!Regex("^[0-9a-fA-F:]+$").matches(value)) return false
        return runCatching { java.net.InetAddress.getByName(value) is java.net.Inet6Address }.getOrDefault(false)
    }

    /** Returns canonical server list or an error message. */
    fun parse(text: String): Result<List<String>> {
        val parts = text.split(',', ' ', '\n', '\t').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return Result.failure(IllegalArgumentException("Enter at least one DNS server address."))
        if (parts.size > 4) return Result.failure(IllegalArgumentException("Use at most four DNS servers."))
        for (part in parts) {
            if (part.startsWith("http") || part.startsWith("tls://") || part.contains('/')) {
                return Result.failure(
                    IllegalArgumentException("Encrypted DNS (DoH/DoT) is not supported in this build. Enter an IPv4 or IPv6 address."),
                )
            }
            if (!isIpv4(part) && !isIpv6(part)) {
                return Result.failure(IllegalArgumentException("“$part” is not a valid IPv4 or IPv6 address."))
            }
        }
        return Result.success(parts.distinct())
    }
}

object PrivacyPolicy {
    /**
     * Resolves the resolver that will actually be configured on the tunnel.
     *
     * Ad blocking can only be reported active when the effective resolver is a
     * known filtering resolver. An explicit non-filtering choice is never
     * silently replaced; it is reported as a conflict instead.
     */
    fun resolveDns(preferences: PrivacyPreferences): ResolvedDns {
        if (preferences.dnsMode == DnsMode.CUSTOM) {
            val valid = preferences.customDnsServers.filter { DnsValidation.isIpv4(it) || DnsValidation.isIpv6(it) }
            return ResolvedDns(
                servers = valid,
                providerLabel = if (valid.isEmpty()) "Custom DNS (invalid)" else "Custom DNS",
                filtering = false,
                adBlockingActive = false,
                conflict = preferences.adBlocking && valid.isNotEmpty(),
                custom = true,
            )
        }

        val chosen = when {
            preferences.dnsMode == DnsMode.PROVIDER -> DnsCatalog.byId(preferences.dnsProviderId)
            preferences.adBlocking -> DnsCatalog.ADGUARD
            else -> null
        } ?: return ResolvedDns(
            servers = emptyList(),
            providerLabel = "Automatic · VPN server DNS",
            filtering = false,
            adBlockingActive = false,
            conflict = false,
            custom = false,
        )

        return ResolvedDns(
            servers = chosen.servers,
            providerLabel = "${chosen.provider} · ${chosen.profile}",
            filtering = chosen.blocksAds,
            adBlockingActive = preferences.adBlocking && chosen.blocksAds,
            conflict = preferences.adBlocking && !chosen.blocksAds,
            custom = false,
        )
    }
}
