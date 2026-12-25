package com.tahmidx.vpn.vpn

import android.app.PendingIntent
import android.content.Intent
import android.net.IpPrefix
import android.net.VpnService
import android.os.Build
import android.util.Log
import com.tahmidx.vpn.BuildConfig
import com.tahmidx.vpn.MainActivity
import com.tahmidx.vpn.privacy.SplitMode
import java.net.InetAddress

/**
 * Production `TunBuilderBase` bridge.
 *
 * Every method is invoked by the native OpenVPN worker thread while
 * `OpenVPNClient::connect()` is running. Security-critical callbacks return
 * `false` unless the corresponding Android operation actually succeeded, which
 * makes OpenVPN abort instead of silently bypassing a failed tunnel rule.
 */
internal class OpenVpn3TunnelBridge(
    private val service: VpnService,
    private val onEvent: (name: String, info: String, error: Boolean, fatal: Boolean) -> Unit,
) {
    private var builder: VpnService.Builder? = null
    private var hasIpv4 = false
    private var hasIpv6 = false
    private var hasDns = false

    fun tunBuilderNew(): Boolean = runCatching {
        builder = service.Builder().apply {
            val configureIntent = Intent(service, MainActivity::class.java)
            setConfigureIntent(
                PendingIntent.getActivity(
                    service,
                    0,
                    configureIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            applySplitTunnel(this)
        }
        hasIpv4 = false
        hasIpv6 = false
        hasDns = false
        true
    }.getOrDefault(false)

    /**
     * Applies per-app routing. Android forbids mixing allowed and disallowed
     * lists on one builder, so exactly one mode is used. The VPN app itself is
     * always excluded by the platform and skipped here to avoid an exception.
     */
    private fun applySplitTunnel(target: VpnService.Builder) {
        val mode = TunnelPolicy.splitMode
        if (mode == SplitMode.ALL) return
        val packages = TunnelPolicy.splitPackages
        if (packages.isEmpty()) return
        // Android's VPN allow/deny lists are applied per UID. A shared UID is
        // only handled consistently when every package in that UID is listed, so
        // expand selected packages to their UID siblings.
        val expanded = linkedSetOf<String>()
        packages.forEach { pkg ->
            expanded += pkg
            runCatching {
                val uid = service.packageManager.getApplicationInfo(pkg, 0).uid
                service.packageManager.getPackagesForUid(uid)?.let { expanded += it }
            }
        }
        expanded.forEach { pkg ->
            if (pkg == service.packageName) return@forEach
            runCatching {
                if (mode == SplitMode.EXCLUDE) {
                    target.addDisallowedApplication(pkg)
                } else {
                    target.addAllowedApplication(pkg)
                }
            }
        }
    }

    fun tunBuilderSetLayer(layer: Int): Boolean = layer == 3

    fun tunBuilderSetRemoteAddress(address: String, ipv6: Boolean): Boolean =
        if (ipv6) TunConfigValidation.isIpv6(address) else TunConfigValidation.isIpv4(address)

    fun tunBuilderAddAddress(
        address: String,
        prefix: Int,
        gateway: String,
        ipv6: Boolean,
        net30: Boolean,
    ): Boolean {
        if (net30) return false
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return false
        val current = builder ?: return false
        return runCatching {
            current.addAddress(address, prefix)
            if (ipv6) hasIpv6 = true else hasIpv4 = true
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetRouteMetricDefault(@Suppress("UNUSED_PARAMETER") metric: Int): Boolean = true

    fun tunBuilderAddRoute(address: String, prefix: Int, @Suppress("UNUSED_PARAMETER") metric: Int, ipv6: Boolean): Boolean {
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return false
        val current = builder ?: return false
        return runCatching {
            current.addRoute(address, prefix)
            if (ipv6) hasIpv6 = true else hasIpv4 = true
            true
        }.getOrDefault(false)
    }

    fun tunBuilderRerouteGateway(ipv4: Boolean, ipv6: Boolean, @Suppress("UNUSED_PARAMETER") flags: Int): Boolean {
        val current = builder ?: return false
        if (!ipv4 && !ipv6) return true
        return runCatching {
            if (ipv4) {
                current.addRoute("0.0.0.0", 0)
                hasIpv4 = true
            }
            if (ipv6) {
                current.addRoute("::", 0)
                hasIpv6 = true
            }
            true
        }.getOrDefault(false)
    }

    fun tunBuilderExcludeRoute(address: String, prefix: Int, @Suppress("UNUSED_PARAMETER") metric: Int, ipv6: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return false
        val current = builder ?: return false
        return runCatching {
            current.excludeRoute(IpPrefix(InetAddress.getByName(address), prefix))
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetDnsOptions(servers: Array<String>, searchDomains: Array<String>): Boolean {
        val current = builder ?: return false
        // A user-selected resolver (ad blocking, provider or custom) replaces the
        // server-pushed list; otherwise the server's DNS is preserved exactly.
        val override = TunnelPolicy.dnsServers
        val effective = if (override.isNotEmpty()) override else servers.toList()
        if (effective.isEmpty()) return false
        if (effective.any { !TunConfigValidation.isValidDnsServer(it) }) return false
        if (override.isEmpty()) {
            // A DNS server from a family without a tunnel address would implicitly
            // allow that family to fall through to the underlying network.
            if (effective.any { TunConfigValidation.isIpv6(it) } && !hasIpv6) return false
            if (effective.any { TunConfigValidation.isIpv4(it) } && !hasIpv4) return false
        } else if (effective.none { if (TunConfigValidation.isIpv6(it)) hasIpv6 else hasIpv4 }) {
            return false
        }
        return runCatching {
            effective.forEach { server ->
                val usable = if (TunConfigValidation.isIpv6(server)) hasIpv6 else hasIpv4
                if (usable) current.addDnsServer(server)
            }
            searchDomains.forEach { domain ->
                if (domain.isNotBlank()) current.addSearchDomain(domain)
            }
            hasDns = true
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetMtu(mtu: Int): Boolean {
        if (!TunConfigValidation.isValidMtu(mtu)) return false
        val current = builder ?: return false
        return runCatching {
            current.setMtu(mtu)
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetSessionName(name: String): Boolean {
        val current = builder ?: return false
        return runCatching {
            current.setSession(TunConfigValidation.sanitizeSessionName(name))
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetAllowFamily(family: Int, allow: Boolean): Boolean {
        if (family != AF_INET && family != AF_INET6) return false
        // Fail closed: never enable fall-through for an address family that has
        // no tunnel address/route/DNS, even if the core requests it. Android
        // blocks unconfigured families by default, which is the desired posture.
        return true
    }

    fun tunBuilderSetAllowLocalDns(@Suppress("UNUSED_PARAMETER") allow: Boolean): Boolean = true

    fun tunBuilderEstablish(): Int {
        val current = builder ?: return -1
        // Refuse to establish an interface with no tunnel DNS: Android would
        // otherwise fall back to the underlying network's resolvers.
        if (!hasDns) return -1
        return runCatching {
            val pfd = current.establish() ?: return -1
            try {
                pfd.detachFd()
            } catch (_: Throwable) {
                runCatching { pfd.close() }
                -1
            }
        }.getOrDefault(-1)
    }

    fun tunBuilderPersist(): Boolean = false

    fun tunBuilderGetLocalNetworks(@Suppress("UNUSED_PARAMETER") ipv6: Boolean): Array<String> = emptyArray()

    fun tunBuilderEstablishLite() {
        // Never called while persist() returns false.
    }

    fun tunBuilderTeardown(@Suppress("UNUSED_PARAMETER") disconnect: Boolean) {
        builder = null
        hasIpv4 = false
        hasIpv6 = false
        hasDns = false
    }

    fun protectSocket(fd: Int): Boolean = runCatching { service.protect(fd) }.getOrDefault(false)

    fun onNativeEvent(name: String, info: String, error: Boolean, fatal: Boolean) {
        // Debug builds log only the typed event name and flags. The free-form
        // info string can contain connection detail, so it is never logged.
        if (BuildConfig.DEBUG) {
            Log.i("TahmidxEngine", "event=$name error=$error fatal=$fatal infoLen=${info.length}")
        }
        onEvent(name, info, error, fatal)
    }

    /**
     * Redacted native diagnostic sink. The C++ layer masks addresses and
     * base64-like runs before the text reaches Java, and release builds never
     * enable it.
     */
    fun onNativeLog(line: String) {
        if (BuildConfig.DEBUG) {
            Log.i("TahmidxEngineLog", line)
        }
    }

    private companion object {
        const val AF_INET = 2
        const val AF_INET6 = 10
    }
}
