package com.tahmidx.vpn.vpn

/**
 * Normalizes a shared OpenVPN profile before it reaches the native engine.
 *
 * Two directives cannot be handed to the pinned OpenVPN 3 Core build as-is:
 *
 * 1. `tls-ciphersuites` is only parsed by OpenVPN 3's OpenSSL backend. In the
 *    mbed TLS build the option is never consumed, so OpenVPN 3 reports it as an
 *    unsupported option and aborts the connection (`status.error`).
 *
 * 2. The mbed TLS backend builds the offered suite list from `tls-cipher` alone
 *    and passes it to `mbedtls_ssl_conf_ciphersuites()`, which replaces the
 *    list for **all** protocol versions. A TLS 1.2-only `tls-cipher` therefore
 *    leaves the ClientHello advertising TLS 1.3 (`supported_versions`) with no
 *    TLS 1.3 suites, and OpenSSL servers abort the handshake with
 *    "no shared cipher" instead of negotiating TLS 1.2.
 *
 * This class removes the `tls-ciphersuites` directive and merges its suites
 * into `tls-cipher`, translated to the names the mbed TLS build resolves.
 * TLS 1.3 suites are listed first so the client keeps offering the stronger
 * protocol. Nothing is downgraded: the TLS minimum, certificate verification,
 * and every suite from the profile are preserved.
 *
 * Only whole, top-level directive lines are rewritten. Inline blocks (`<ca>`,
 * `<cert>`, `<key>`, `<tls-crypt-v2>`, …), comments and the exact line endings
 * are preserved byte for byte.
 */
internal object OpenVpnProfileCompat {
    private const val TLS_CIPHERSUITES = "tls-ciphersuites"
    private const val TLS_CIPHER = "tls-cipher"

    /**
     * IANA suite names used by profiles, mapped to the names the mbed TLS build
     * resolves. mbed TLS 3.6 spells TLS 1.3 suites `TLS1-3-…` and only accepts
     * those names in `mbedtls_ssl_get_ciphersuite_id()`.
     */
    private val TLS_1_3_SUITE_NAMES = mapOf(
        "TLS_AES_256_GCM_SHA384" to "TLS1-3-AES-256-GCM-SHA384",
        "TLS_AES_128_GCM_SHA256" to "TLS1-3-AES-128-GCM-SHA256",
        "TLS_CHACHA20_POLY1305_SHA256" to "TLS1-3-CHACHA20-POLY1305-SHA256",
        "TLS_AES_128_CCM_SHA256" to "TLS1-3-AES-128-CCM-SHA256",
        "TLS_AES_128_CCM_8_SHA256" to "TLS1-3-AES-128-CCM-8-SHA256",
    )

    private val WHITESPACE = Regex("\\s+")

    fun normalize(profile: String): String {
        if (profile.isEmpty()) return profile

        val lines = profile.split("\n")
        val directives = topLevelDirectives(lines)
        val suites = LinkedHashSet<String>()
        lines.forEachIndexed { index, line ->
            if (directives[index] == TLS_CIPHERSUITES) {
                suites.addAll(parseSuites(line.trim().substringAfter(' ', "")))
            }
        }
        if (suites.isEmpty()) return profile

        var mergedIntoExisting = false
        val lineEnding = if (profile.contains("\r\n")) "\r" else ""
        val kept = ArrayList<String>(lines.size)
        lines.forEachIndexed { index, line ->
            when {
                directives[index] == TLS_CIPHERSUITES -> Unit
                directives[index] == TLS_CIPHER && !mergedIntoExisting -> {
                    mergedIntoExisting = true
                    val existing = line.trim().substringAfter(' ', "").trim()
                    val merged = (suites + existing.split(':'))
                        .map(String::trim)
                        .filter { it.isNotEmpty() }
                        .distinct()
                    kept.add("$TLS_CIPHER ${merged.joinToString(":")}$lineEnding")
                }
                else -> kept.add(line)
            }
        }

        if (!mergedIntoExisting) {
            kept.add("$TLS_CIPHER ${suites.joinToString(":")}$lineEnding")
        }

        return kept.joinToString("\n")
    }

    /**
     * Returns the lowercase directive name for each top-level option line and
     * null for blank lines, comments and inline-block content.
     */
    private fun topLevelDirectives(lines: List<String>): Array<String?> {
        val directives = arrayOfNulls<String>(lines.size)
        var block: String? = null
        lines.forEachIndexed { index, line ->
            val trimmed = line.trim()
            val lower = trimmed.lowercase()
            if (block != null) {
                if (lower == "</$block>") block = null
                return@forEachIndexed
            }
            if (lower.startsWith("<") && lower.endsWith(">") && !lower.startsWith("</")) {
                block = lower.removePrefix("<").removeSuffix(">")
                return@forEachIndexed
            }
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) {
                return@forEachIndexed
            }
            directives[index] = lower.split(WHITESPACE, limit = 2).first()
        }
        return directives
    }

    private fun parseSuites(value: String): List<String> =
        value.split(':')
            .map(String::trim)
            .filter { it.isNotEmpty() }
            .map { TLS_1_3_SUITE_NAMES[it] ?: it }
}
