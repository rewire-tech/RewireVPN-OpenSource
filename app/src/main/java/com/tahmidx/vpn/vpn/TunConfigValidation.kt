package com.tahmidx.vpn.vpn

import java.net.Inet6Address
import java.net.InetAddress

/**
 * Pure validation used by the Android TUN builder bridge. Kept free of Android
 * types so it can be unit tested on the JVM.
 */
internal object TunConfigValidation {
    private val ipv4Pattern = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    fun isIpv4(value: String): Boolean {
        if (!ipv4Pattern.matches(value)) return false
        return value.split('.').all { part ->
            part.isNotEmpty() && part.length <= 3 && part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    fun isIpv6(value: String): Boolean {
        if (!value.contains(':')) return false
        return try {
            InetAddress.getByName(value) is Inet6Address
        } catch (_: Exception) {
            false
        }
    }

    fun isValidAddress(value: String, prefix: Int, ipv6: Boolean): Boolean {
        val max = if (ipv6) 128 else 32
        if (prefix !in 0..max) return false
        return if (ipv6) isIpv6(value) else isIpv4(value)
    }

    fun isValidMtu(mtu: Int): Boolean = mtu in 1280..9000

    fun sanitizeSessionName(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "Rewire VPN"
        return trimmed.take(80)
    }

    fun isValidDnsServer(value: String): Boolean = isIpv4(value) || isIpv6(value)
}
