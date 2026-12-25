package com.tahmidx.vpn

import com.tahmidx.vpn.data.social.SocialLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialLinksTest {

    @Test
    fun `hub contains the four brand destinations`() {
        assertEquals(listOf("Facebook", "YouTube", "Telegram", "WhatsApp"), SocialLinks.all.map { it.label })
        assertEquals(4, SocialLinks.all.map { it.id }.distinct().size)
    }

    @Test
    fun `brand links are https and on official hosts`() {
        assertTrue(SocialLinks.isSafeWebUrl(SocialLinks.FACEBOOK_URL))
        assertTrue(SocialLinks.isSafeWebUrl(SocialLinks.YOUTUBE_URL))
        assertTrue(SocialLinks.isSafeWebUrl(SocialLinks.TELEGRAM_URL))
        assertTrue(SocialLinks.facebook.enabled)
        assertTrue(SocialLinks.youtube.enabled)
        assertTrue(SocialLinks.telegram.enabled)
    }

    @Test
    fun `the Rewire support destinations are enabled`() {
        assertEquals("https://t.me/rewirevpn", SocialLinks.TELEGRAM_URL)
        assertEquals("https://wa.me/8801811151919", SocialLinks.WHATSAPP_URL)
        assertEquals(SocialLinks.WHATSAPP_URL, SocialLinks.validatedWhatsAppUrl(SocialLinks.WHATSAPP_URL))
        assertTrue(SocialLinks.whatsapp.enabled)
        assertEquals(SocialLinks.WHATSAPP_URL, SocialLinks.whatsapp.url)
    }

    @Test
    fun `real whatsapp destinations are accepted`() {
        assertEquals(
            "https://wa.me/15551234567",
            SocialLinks.validatedWhatsAppUrl("https://wa.me/15551234567"),
        )
        assertEquals(
            "https://chat.whatsapp.com/ABCdef123456",
            SocialLinks.validatedWhatsAppUrl("https://chat.whatsapp.com/ABCdef123456"),
        )
        assertEquals(
            "https://whatsapp.com/channel/ABCdef123456",
            SocialLinks.validatedWhatsAppUrl("https://whatsapp.com/channel/ABCdef123456"),
        )
    }

    @Test
    fun `cleartext or foreign destinations are rejected`() {
        assertNull(SocialLinks.validatedWhatsAppUrl("http://wa.me/15551234567"))
        assertNull(SocialLinks.validatedWhatsAppUrl("https://wa.me/123"))
        assertNull(SocialLinks.validatedWhatsAppUrl("https://example.com/15551234567"))
        assertNull(SocialLinks.validatedWhatsAppUrl(null))
        assertFalse(SocialLinks.isSafeWebUrl("https://evil.example.com/tahmidx"))
        assertFalse(SocialLinks.isSafeWebUrl("javascript:alert(1)"))
        assertFalse(SocialLinks.isSafeWebUrl("https://user:pass@facebook.com/page"))
    }
}
