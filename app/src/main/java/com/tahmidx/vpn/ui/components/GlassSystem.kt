package com.tahmidx.vpn.ui.components

import android.app.ActivityManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/**
 * Rewire Glass design tokens and capability-aware rendering.
 *
 * Real backdrop sampling is implemented only on Android 12+ (API 31+) devices
 * that are not low-RAM, using Compose GraphicsLayer + hardware RenderEffect.
 * Older/constrained devices get opaque-enough translucent surfaces with the
 * same borders and proportions — no software blur, no full-screen bitmaps.
 */

@Composable
fun isDarkRewireTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** True when hardware RenderEffect blur is available and sensible to use. */
@Composable
fun rememberBackdropBlurSupported(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !(context.getSystemService(ActivityManager::class.java)?.isLowRamDevice ?: false)
    }
}

/** Very restrained neutral background brush; no colored blobs, mesh or neon. */
@Composable
fun rewireBackgroundBrush(): Brush {
    val dark = isDarkRewireTheme()
    return if (dark) {
        Brush.verticalGradient(
            0f to Color(0xFF171717),
            0.45f to Color(0xFF101010),
            1f to Color(0xFF0B0B0B),
        )
    } else {
        Brush.verticalGradient(
            0f to Color(0xFFFDFDFB),
            0.45f to Color(0xFFF5F5F2),
            1f to Color(0xFFEDEDE9),
        )
    }
}

/** Neutral background modifier: restrained vertical tonal gradient + soft top luminance. */
@Composable
fun Modifier.rewireBackground(): Modifier {
    val baseBrush = rewireBackgroundBrush()
    val dark = isDarkRewireTheme()
    return this
        .background(baseBrush)
        .drawBehind {
            drawRect(
                brush = Brush.radialGradient(
                    colors = if (dark) {
                        listOf(Color.White.copy(alpha = 0.05f), Color.Transparent)
                    } else {
                        listOf(Color.White.copy(alpha = 0.65f), Color.Transparent)
                    },
                    center = Offset(size.width * 0.5f, -size.height * 0.05f),
                    radius = size.maxDimension * 0.85f,
                ),
            )
        }
}

/** Full-screen neutral background shared by primary and secondary surfaces. */
@Composable
fun RewireBackgroundBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            modifier = modifier.fillMaxSize().rewireBackground(),
            content = content,
        )
    }
}

@Composable
fun glassSurfaceColor(stronger: Boolean = false): Color {
    val dark = isDarkRewireTheme()
    return if (dark) {
        Color(0xFF262626).copy(alpha = if (stronger) 0.68f else 0.56f)
    } else {
        Color.White.copy(alpha = if (stronger) 0.84f else 0.70f)
    }
}

@Composable
fun glassBorderBrush(): Brush {
    val dark = isDarkRewireTheme()
    return if (dark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.055f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFF8E8E86).copy(alpha = 0.30f),
            ),
        )
    }
}

@Composable
fun glassShadowColor(): Color {
    val dark = isDarkRewireTheme()
    return if (dark) Color.Black.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.12f)
}

/**
 * Restrained frosted-glass container. Used only where grouping is meaningful
 * (Home hero/location/controls, settings sections, list sheets, dialogs).
 * No nested glass cards inside each other; rows inside remain transparent.
 */
@Composable
fun RewireGlassSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shadowElevation: Dp = 5.dp,
    stronger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = glassBorderBrush()
    val fill = glassSurfaceColor(stronger = stronger)
    val shadow = glassShadowColor()
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(
            modifier = modifier
                .shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    clip = false,
                    ambientColor = shadow,
                    spotColor = shadow,
                )
                .clip(shape)
                .background(fill, shape)
                .border(BorderStroke(1.dp, border), shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

/**
 * Reusable real backdrop-blur layer.
 *
 * Records the page content once per draw pass into a hardware GraphicsLayer,
 * draws it sharp, then records the dock-sized slice of that same layer into a
 * second GraphicsLayer with a hardware BlurEffect and clips it to the floating
 * dock pill on top. Only the dock-sized slice is blurred; foreground dock text
 * and icons are drawn separately afterwards and therefore stay razor sharp.
 * When [enabled] is false (API < 31, low-RAM devices, or no dock visible) this
 * simply draws the content with zero offscreen layers.
 */
@Composable
fun Modifier.glassBackdropLayer(
    bounds: Rect?,
    cornerRadius: Dp,
    blurRadius: Dp,
    enabled: Boolean,
): Modifier {
    val contentLayer = rememberGraphicsLayer()
    val glassLayer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val radiusPx = with(density) { blurRadius.toPx() }
    val cornerPx = with(density) { cornerRadius.toPx() }
    val blurEffect = remember(radiusPx) {
        BlurEffect(radiusX = radiusPx, radiusY = radiusPx, edgeTreatment = TileMode.Clamp)
    }
    val clip = remember(bounds, cornerPx) {
        bounds?.takeIf { it.width > 0f && it.height > 0f }?.let { rect ->
            Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = rect,
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    ),
                )
            }
        }
    }
    SideEffect {
        glassLayer.renderEffect = if (enabled) blurEffect else null
    }
    if (!enabled) return this
    return this.drawWithContent {
        val rect = bounds
        if (rect == null || rect.width <= 0f || rect.height <= 0f) {
            drawContent()
            return@drawWithContent
        }
        val width = rect.width.roundToInt()
        val height = rect.height.roundToInt()
        if (width <= 0 || height <= 0) {
            drawContent()
            return@drawWithContent
        }
        contentLayer.record { this@drawWithContent.drawContent() }
        drawLayer(contentLayer)
        glassLayer.record(size = IntSize(width, height)) {
            translate(left = -rect.left, top = -rect.top) {
                drawLayer(contentLayer)
            }
        }
        clip?.let { path ->
            clipPath(path) {
                translate(left = rect.left, top = rect.top) {
                    drawLayer(glassLayer)
                }
            }
        }
    }
}

/**
 * Frosted-glass dialog container used instead of opaque AlertDialog surfaces.
 * Native Dialog scrim stays in place; backdrop sampling across windows would
 * require screen capture and is intentionally not used.
 */
@Composable
fun RewireGlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val border = glassBorderBrush()
    val shadow = glassShadowColor()
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .shadow(
                        elevation = 18.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = shadow,
                        spotColor = shadow,
                    )
                    .clip(shape)
                    .background(glassDialogColor(), shape)
                    .border(BorderStroke(1.dp, border), shape),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    content()
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(Modifier.weight(1f))
                        if (dismissButton != null) {
                            dismissButton()
                            Spacer(Modifier.width(8.dp))
                        }
                        confirmButton()
                    }
                }
            }
        }
    }
}

@Composable
fun glassDialogColor(): Color {
    val dark = isDarkRewireTheme()
    return if (dark) Color(0xFF1E1E1E).copy(alpha = 0.97f) else Color(0xFFFCFCFA).copy(alpha = 0.97f)
}
