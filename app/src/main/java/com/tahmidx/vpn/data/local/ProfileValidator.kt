package com.tahmidx.vpn.data.local

/** Conservative import checks; native OpenVPN parsing and certificate verification remain required. */
object ProfileValidator {
    private val inlineBlocks = setOf("ca", "cert", "key", "tls-auth", "tls-crypt", "tls-crypt-v2")
    private val inlineDirectives = inlineBlocks + setOf("auth-user-pass")
    private val allowed = setOf(
        "client", "dev", "dev-type", "proto", "remote", "remote-random", "remote-cert-tls",
        "verify-x509-name", "resolv-retry", "nobind", "persist-key", "persist-tun", "auth",
        "auth-nocache", "cipher", "data-ciphers", "data-ciphers-fallback", "tls-version-min",
        "tls-cipher", "tls-ciphersuites", "key-direction", "verb", "mute", "keepalive", "ping", "ping-restart",
        "connect-retry", "connect-retry-max", "tun-mtu", "mssfix", "route", "route-delay",
        "redirect-gateway", "dhcp-option", "pull", "pull-filter", "explicit-exit-notify",
        "sndbuf", "rcvbuf", "disable-dco", "tls-client", "hand-window", "link-mtu",
    ) + inlineDirectives
    private val forbidden = setOf(
        "config", "cd", "chroot", "plugin", "script-security", "up", "down", "route-up",
        "ipchange", "client-connect", "client-disconnect", "learn-address", "management",
        "askpass", "pkcs12", "secret", "crl-verify", "extra-certs", "dh", "setenv",
        "http-proxy-user-pass", "tls-export-cert", "user", "group",
    )

    fun validate(text: String): String? {
        if (text.isBlank() || '\u0000' in text || text.toByteArray(Charsets.UTF_8).size > 512 * 1024) return "Profile is empty or too large."
        var block: String? = null
        var blockHasContent = false
        var client = false
        var remote = false
        var certificateValidation = false
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith('#') || line.startsWith(';')) continue
            if (block != null) {
                if (line.equals("</$block>", ignoreCase = true)) {
                    if (!blockHasContent) return "Profile contains an empty inline block."
                    block = null
                } else {
                    if (line.startsWith('<')) return "Profile contains an invalid inline block."
                    blockHasContent = true
                }
                continue
            }
            if (line.startsWith('<')) {
                val name = line.removePrefix("<").removeSuffix(">").lowercase()
                if (!line.endsWith('>') || name !in inlineBlocks) return "Profile contains an unsupported inline block."
                block = name
                blockHasContent = false
                continue
            }
            val parts = line.split(Regex("\\s+"), limit = 2)
            val directive = parts[0].lowercase()
            val arguments = parts.getOrElse(1) { "" }.trim()
            // Credential prompting and JNI handoff have not been implemented yet.
            // Refuse such profiles rather than imply password authentication works.
            if (directive == "auth-user-pass") return "Username/password profiles are not supported yet."
            if (directive in forbidden || directive !in allowed || (directive in inlineDirectives && arguments.isNotEmpty())) return "Profile contains a disallowed directive or local file reference."
            if (directive == "client") client = true
            if (directive == "remote" && arguments.isNotEmpty()) remote = true
            if (directive == "remote-cert-tls" && arguments.equals("server", true)) certificateValidation = true
        }
        if (block != null || !client || !remote || !certificateValidation) return "Profile must be a complete client configuration with server certificate validation."
        return null
    }
}
