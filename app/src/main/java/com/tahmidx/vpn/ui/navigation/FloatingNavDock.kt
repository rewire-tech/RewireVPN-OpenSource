package com.tahmidx.vpn.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.ui.components.glassBorderBrush
import com.tahmidx.vpn.ui.components.glassShadowColor
import com.tahmidx.vpn.ui.components.isDarkRewireTheme
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxSpacing

/**
 * Refined floating glass navigation dock.
 *
 * A slim, detached centered pill. Active selection is communicated by a small
 * Electric Lime signal dot and an accented monochrome icon rather than a large
 * lime capsule. Real backdrop sampling remains rendered by the page's hardware
 * GraphicsLayer blur on supported devices; foreground icons/labels stay sharp.
 */
@Composable
fun FloatingNavDock(
    selected: AppDestination,
    onSelect: (AppDestination) -> Unit,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = false,
    onBoundsChanged: ((Rect?) -> Unit)? = null,
) {
    val accent = LocalRewireAccent.current
    val dark = isDarkRewireTheme()
    val shape = RoundedCornerShape(28.dp)
    val fill = if (dark) {
        Color(0xFF1A1A1A).copy(alpha = if (blurEnabled) 0.64f else 0.94f)
    } else {
        Color.White.copy(alpha = if (blurEnabled) 0.72f else 0.95f)
    }
    val border = glassBorderBrush()
    val shadow = glassShadowColor()
    val currentOnBoundsChanged by rememberUpdatedState(onBoundsChanged)
    var lastReported by remember { mutableStateOf<Rect?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            if (lastReported != null) currentOnBoundsChanged?.invoke(null)
        }
    }

    Box(
        modifier = modifier
            .width(292.dp)
            .height(56.dp)
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInRoot()
                if (bounds != lastReported) {
                    lastReported = bounds
                    currentOnBoundsChanged?.invoke(bounds)
                }
            }
            .shadow(
                elevation = 9.dp,
                shape = shape,
                clip = false,
                ambientColor = shadow,
                spotColor = shadow,
            )
            .clip(shape)
            .background(fill)
            .border(BorderStroke(1.dp, border), shape)
            .padding(horizontal = 5.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            AppDestination.entries.forEach { item ->
                val active = item == selected
                val duration = if (reduceMotion) 0 else 160
                val iconTint by animateColorAsState(
                    targetValue = if (active) accent.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(duration),
                    label = "dock icon",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(duration),
                    label = "dock label",
                )
                val dotAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = tween(duration),
                    label = "dock signal dot",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = { onSelect(item) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .size(3.dp)
                                .clip(CircleShape)
                                .background(accent.fill.copy(alpha = dotAlpha)),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
