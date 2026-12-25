package com.tahmidx.vpn.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

/** 4 dp-based spacing scale shared by every screen. */
object TahmidxSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

/** Durations in milliseconds. Every animated component honours "Reduce motion". */
object TahmidxMotion {
    const val quick = 140
    const val standard = 220
    const val expressive = 300

    /** Splash hand-off animation budget (fade + slight scale). */
    const val splash = 320

    /** Bounded unlock verification presentation (seconds are backend/default driven). */
    const val gateUnlockMillis = 3000L

    /** Live traffic graph sampling cadence. */
    const val trafficSampleMillis = 1000L
}

/** Corner radii scale for Rewire Glass 2.0. */
object TahmidxRadius {
    val small = 12.dp
    val medium = 16.dp
    val large = 24.dp
    val xl = 32.dp
    val pill = 999.dp
}

/** Consistent, restrained Material 3 shapes. */
val TahmidxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Immutable
data class TahmidxVisualPreferences(
    /** System follows the Android light/dark setting; it is the default. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reduceMotion: Boolean = false,
)
