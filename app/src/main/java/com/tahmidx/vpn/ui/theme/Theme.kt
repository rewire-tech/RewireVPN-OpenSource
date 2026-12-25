package com.tahmidx.vpn.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * RewireVPN Rewire Glass 2.0 colour schemes.
 *
 * Independent dark and light drawings from the official palette: Carbon Black
 * (#101010), Deep Graphite (#1C1C1C), Electric Lime (#C8FF00), Silver Titanium
 * (#B4B4BC) and Porcelain White (#F5F5F2). Electric Lime is the only accent;
 * red is reserved for genuine errors. Dynamic wallpaper colours are never used.
 */
private val RewireDarkColors = darkColorScheme(
    primary = BrandPalette.ElectricLime,
    onPrimary = BrandPalette.LimeInk,
    primaryContainer = Color(0xFF2A3300),
    onPrimaryContainer = Color(0xFFE6FFA8),
    secondary = Color(0xFFC7C7C0),
    onSecondary = Color(0xFF1B1B1A),
    secondaryContainer = Color(0xFF262626),
    onSecondaryContainer = Color(0xFFECECE7),
    tertiary = BrandPalette.SilverTitanium,
    onTertiary = Color(0xFF1B1B1A),
    tertiaryContainer = Color(0xFF2A2A2A),
    onTertiaryContainer = Color(0xFFECECE7),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF4A1515),
    onErrorContainer = Color(0xFFFFDAD6),
    background = BrandPalette.CarbonBlack,
    onBackground = BrandPalette.PorcelainWhite,
    surface = Color(0xFF171717),
    onSurface = BrandPalette.PorcelainWhite,
    surfaceVariant = Color(0xFF202020),
    onSurfaceVariant = Color(0xFFA8A8A2),
    surfaceContainerLowest = Color(0xFF0B0B0B),
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF171717),
    surfaceContainerHigh = Color(0xFF1D1D1D),
    surfaceContainerHighest = Color(0xFF242424),
    outline = Color(0xFF71716C),
    outlineVariant = Color(0xFF2E2E2B),
    scrim = Color(0xFF000000),
)

private val RewireLightColors = lightColorScheme(
    // Typography/icons stay graphite on porcelain; Electric Lime is a signal/fill accent.
    primary = BrandPalette.CarbonBlack,
    onPrimary = Color(0xFFFFFFFF),
    // Electric Lime remains the filled accent with Carbon Black content.
    primaryContainer = BrandPalette.ElectricLime,
    onPrimaryContainer = BrandPalette.CarbonBlack,
    secondary = Color(0xFF5C5C58),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECECE7),
    onSecondaryContainer = Color(0xFF1D1D1B),
    tertiary = Color(0xFF5C5C58),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4E4DE),
    onTertiaryContainer = Color(0xFF1D1D1B),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = BrandPalette.PorcelainWhite,
    onBackground = BrandPalette.CarbonBlack,
    surface = Color(0xFFFFFFFF),
    onSurface = BrandPalette.CarbonBlack,
    surfaceVariant = Color(0xFFECECE7),
    onSurfaceVariant = Color(0xFF5C5C58),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAF7),
    surfaceContainer = BrandPalette.PorcelainWhite,
    surfaceContainerHigh = Color(0xFFEFEFEA),
    surfaceContainerHighest = Color(0xFFE8E8E3),
    outline = Color(0xFF7A7A74),
    outlineVariant = Color(0xFFD6D6CF),
    scrim = Color(0xFF000000),
)

/** Single-accent tokens (fill / onFill / content) for custom controls. */
val LocalRewireAccent = staticCompositionLocalOf { DarkAccentColors }

/** Chart palette: Electric Lime incoming, neutral titanium outgoing. */
@androidx.compose.runtime.Immutable
data class RewireChartColors(
    val download: Color,
    val upload: Color,
    val grid: Color,
    val track: Color,
)

private val DarkChartColors = RewireChartColors(
    download = BrandPalette.ElectricLime,
    upload = BrandPalette.SilverTitanium,
    grid = Color(0xFF2B2B2B),
    track = Color(0xFF3A3A38),
)

private val LightChartColors = RewireChartColors(
    download = BrandPalette.CarbonBlack,
    upload = Color(0xFF7C7C86),
    grid = Color(0xFFE2E2DC),
    track = Color(0xFFD6D6CE),
)

val LocalRewireChartColors = staticCompositionLocalOf { DarkChartColors }

/** Theme preference selected by the user. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** True when the selected mode should render the dark drawing. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun TahmidxVpnTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) RewireDarkColors else RewireLightColors
    val accent = if (darkTheme) DarkAccentColors else LightAccentColors
    val chart = if (darkTheme) DarkChartColors else LightChartColors

    CompositionLocalProvider(
        LocalRewireAccent provides accent,
        LocalRewireChartColors provides chart,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            shapes = TahmidxShapes,
            content = content,
        )
    }
}
