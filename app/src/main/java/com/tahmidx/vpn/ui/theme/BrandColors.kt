package com.tahmidx.vpn.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Official RewireVPN identity colours.
 *
 * The supplied mark keeps its Carbon Black field, Porcelain White and Electric
 * Lime artwork. The rest of the application uses a strict single-accent design
 * system: Electric Lime is the only brand accent and every other colour is a
 * neutral grayscale. Red is reserved for genuine errors and the YouTube
 * Subscribe action.
 */
object BrandPalette {
    /** Primary dark field and brand mark background. */
    val CarbonBlack = Color(0xFF101010)

    /** Primary light field and high-emphasis text on dark. */
    val PorcelainWhite = Color(0xFFF5F5F2)

    /** The single brand accent. */
    val ElectricLime = Color(0xFFC8FF00)

    /** Supporting neutral tone in the identity sheet. */
    val SilverTitanium = Color(0xFFB4B4BC)

    /** Deep Graphite: neutral glass container foundation. */
    val DeepGraphite = Color(0xFF1C1C1C)

    val CarbonRaised = Color(0xFF171717)
    val CarbonSurface = Color(0xFF1D1D1D)
    val CarbonHighest = Color(0xFF242424)
    val CarbonOutline = Color(0xFF3A3A38)
    val LimePressed = Color(0xFFB5E600)
    val LimeInk = Color(0xFF1A2000)

    /** Retained token for legacy contrast references; v0.9 refinement uses graphite ink. */
    val LimeContentLight = Color(0xFF3F4D00)

    /** Graphite ink used for high-emphasis typography on light surfaces. */
    val GraphiteInk = Color(0xFF232323)
}

/**
 * Single-accent tokens shared by custom controls.
 *
 * - [fill]: Electric Lime used for primary fills, selected indicators and enabled controls.
 * - [onFill]: Carbon Black content placed on an Electric Lime fill.
 * - [content]: accent used for text/icons on neutral surfaces (Electric Lime on dark,
 *   an accessible dark-olive tonal variant on light).
 */
@Immutable
data class RewireAccentColors(
    val fill: Color,
    val onFill: Color,
    val content: Color,
)

internal val DarkAccentColors = RewireAccentColors(
    fill = BrandPalette.ElectricLime,
    onFill = BrandPalette.CarbonBlack,
    content = BrandPalette.ElectricLime,
)

internal val LightAccentColors = RewireAccentColors(
    fill = BrandPalette.ElectricLime,
    onFill = BrandPalette.CarbonBlack,
    // On porcelain light surfaces, typography stays crisp graphite/carbon;
    // Electric Lime is reserved for fills, indicators and chart signals.
    content = BrandPalette.CarbonBlack,
)
