package com.tahmidx.vpn.ui.components

/**
 * Converts an ISO 3166-1 alpha-2 code into a regional-indicator flag emoji.
 * Returns null for anything that is not exactly two ASCII letters, so callers
 * can fall back to the plain code.
 */
internal object CountryFlags {
    fun emoji(code: String): String? {
        val normalized = code.trim().uppercase()
        if (normalized.length != 2 || normalized.any { it !in 'A'..'Z' }) return null

        val first = Character.toChars(0x1F1E6 + (normalized[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (normalized[1] - 'A'))
        return String(first) + String(second)
    }
}
