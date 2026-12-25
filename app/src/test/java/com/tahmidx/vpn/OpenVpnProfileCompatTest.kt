package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.OpenVpnProfileCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenVpnProfileCompatTest {

    @Test
    fun `merges tls-ciphersuites into tls-cipher with mbed tls names`() {
        val profile = """
            client
            dev tun
            tls-cipher TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256
            tls-ciphersuites TLS_AES_256_GCM_SHA384:TLS_AES_128_GCM_SHA256:TLS_CHACHA20_POLY1305_SHA256
            tls-version-min 1.2
        """.trimIndent()

        val normalized = OpenVpnProfileCompat.normalize(profile)

        assertFalse(normalized.contains("tls-ciphersuites"))
        val cipherLine = normalized.lines().single { it.startsWith("tls-cipher ") }
        assertEquals(
            "tls-cipher TLS1-3-AES-256-GCM-SHA384:TLS1-3-AES-128-GCM-SHA256:" +
                "TLS1-3-CHACHA20-POLY1305-SHA256:TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256",
            cipherLine,
        )
        assertTrue(normalized.contains("tls-version-min 1.2"))
    }

    @Test
    fun `merges even when tls-cipher precedes tls-ciphersuites`() {
        val profile = "tls-cipher TLS-ECDHE-ECDSA-WITH-AES-256-GCM-SHA384\n" +
            "tls-ciphersuites TLS_AES_128_GCM_SHA256\n" +
            "client\n"

        val normalized = OpenVpnProfileCompat.normalize(profile)

        assertEquals(
            "tls-cipher TLS1-3-AES-128-GCM-SHA256:TLS-ECDHE-ECDSA-WITH-AES-256-GCM-SHA384\n" +
                "client\n",
            normalized,
        )
    }

    @Test
    fun `adds a tls-cipher line when the profile has none`() {
        val profile = "client\ntls-ciphersuites TLS_AES_256_GCM_SHA384\n"

        val normalized = OpenVpnProfileCompat.normalize(profile)

        assertTrue(normalized.contains("tls-cipher TLS1-3-AES-256-GCM-SHA384"))
        assertEquals(2, normalized.lines().count { it.isNotBlank() })
    }

    @Test
    fun `keeps unknown suite names untouched`() {
        val profile = "tls-cipher TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256\n" +
            "tls-ciphersuites TLS_FUTURE_SUITE\n"

        val normalized = OpenVpnProfileCompat.normalize(profile)

        assertTrue(normalized.contains("TLS_FUTURE_SUITE"))
    }

    @Test
    fun `ignores tls-ciphersuites inside inline blocks`() {
        val profile = """
            client
            <ca>
            tls-ciphersuites TLS_AES_128_GCM_SHA256
            </ca>
            tls-ciphersuites TLS_AES_256_GCM_SHA384
        """.trimIndent()

        val normalized = OpenVpnProfileCompat.normalize(profile)

        assertTrue(normalized.contains("<ca>\ntls-ciphersuites TLS_AES_128_GCM_SHA256\n</ca>"))
        assertTrue(normalized.contains("tls-cipher TLS1-3-AES-256-GCM-SHA384"))
        assertEquals(1, normalized.lines().count { it.startsWith("tls-cipher ") })
    }

    @Test
    fun `preserves other directives and CRLF line endings`() {
        val profile = "client\r\ntls-cipher TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256\r\n" +
            "tls-ciphersuites TLS_AES_256_GCM_SHA384\r\nverb 3\r\n"

        val normalized = OpenVpnProfileCompat.normalize(profile)

        assertEquals(
            "client\r\ntls-cipher TLS1-3-AES-256-GCM-SHA384:TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256\r\n" +
                "verb 3\r\n",
            normalized,
        )
    }

    @Test
    fun `leaves a profile without tls-ciphersuites untouched`() {
        val profile = "client\ndev tun\ntls-cipher TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256\n"

        assertEquals(profile, OpenVpnProfileCompat.normalize(profile))
    }

    @Test
    fun `leaves an empty profile empty`() {
        assertEquals("", OpenVpnProfileCompat.normalize(""))
    }
}
