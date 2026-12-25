package com.tahmidx.vpn.data.social

import androidx.annotation.DrawableRes
import com.tahmidx.vpn.R
import java.net.URI

/**
 * One social destination.
 *
 * [url] is null when no *valid* destination exists, which renders the platform
 * in a disabled state instead of navigating somewhere guessed.
 */
data class SocialPlatform(
    val id: String,
    val label: String,
    @DrawableRes val icon: Int,
    val brandColor: Long,
    val url: String?,
) {
    val enabled: Boolean get() = url != null
}

/**
 * Brand destinations. Only HTTPS URLs on the official platform hosts are
 * opened, and WhatsApp requires a real destination (phone number, group invite
 * or channel) — a `wa.me/<username>` path is not valid.
 */
object SocialLinks {
    const val FACEBOOK_URL = "https://facebook.com/rewire.page"
    const val YOUTUBE_URL = "https://www.youtube.com/@tahmidxtech"
    const val YOUTUBE_CHANNEL_ID = "UCoUdBfQaAY64UEvEi4zsqtA"
    const val YOUTUBE_CHANNEL_NAME = "TahmidX Tech"
    const val TELEGRAM_URL = "https://t.me/rewirevpn"

    /** International digits only; the plus sign is intentionally omitted. */
    const val WHATSAPP_URL = "https://wa.me/8801811151919"

    private val ALLOWED_HOSTS = setOf(
        "facebook.com",
        "www.facebook.com",
        "m.facebook.com",
        "youtube.com",
        "www.youtube.com",
        "youtu.be",
        "t.me",
        "telegram.me",
        "wa.me",
        "chat.whatsapp.com",
        "whatsapp.com",
        "www.whatsapp.com",
    )

    val facebook = SocialPlatform(
        id = "facebook",
        label = "Facebook",
        icon = R.drawable.ic_facebook,
        brandColor = 0xFF1877F2,
        url = FACEBOOK_URL,
    )
    val youtube = SocialPlatform(
        id = "youtube",
        label = "YouTube",
        icon = R.drawable.ic_social_youtube,
        brandColor = 0xFFFF0033,
        url = YOUTUBE_URL,
    )
    val telegram = SocialPlatform(
        id = "telegram",
        label = "Telegram",
        icon = R.drawable.ic_social_telegram,
        brandColor = 0xFF29A9EB,
        url = TELEGRAM_URL,
    )
    val whatsapp = SocialPlatform(
        id = "whatsapp",
        label = "WhatsApp",
        icon = R.drawable.ic_social_whatsapp,
        brandColor = 0xFF25D366,
        url = validatedWhatsAppUrl(WHATSAPP_URL),
    )

    val all: List<SocialPlatform> = listOf(facebook, youtube, telegram, whatsapp)

    /** True only for HTTPS destinations on an official platform host. */
    fun isSafeWebUrl(raw: String?): Boolean {
        val uri = raw?.let { runCatching { URI(it) }.getOrNull() } ?: return false
        if (!uri.scheme.equals("https", true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host in ALLOWED_HOSTS && uri.userInfo == null
    }

    /**
     * `wa.me` expects a phone number (`/15551234567`), not a username, and
     * WhatsApp group/channel links use their own hosts. Anything else stays
     * disabled rather than guessing a destination.
     */
    fun validatedWhatsAppUrl(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (!isSafeWebUrl(value)) return null
        val uri = URI(value)
        val path = uri.path.orEmpty()
        return when (uri.host?.lowercase()) {
            "wa.me" -> if (Regex("^/[0-9]{6,15}$").matches(path)) value else null
            "chat.whatsapp.com" -> if (Regex("^/[A-Za-z0-9_-]{10,}$").matches(path)) value else null
            "whatsapp.com", "www.whatsapp.com" ->
                if (Regex("^/channel/[A-Za-z0-9_-]{10,}$").matches(path)) value else null
            else -> null
        }
    }
}
