package com.tahmidx.vpn.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.ui.model.ConnectionStatus
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxMotion
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature Home connection control: precision radial hardware geometry with
 * subtle graphite ticks/rings and one dominant circular power disc. Electric
 * Lime fills the disc only while the engine confirms Connected. Pressing gives
 * restrained scale + haptic feedback; no continuous decorative animation runs.
 */
@Composable
fun ConnectionHero(
    status: ConnectionStatus,
    title: String,
    supporting: String,
    reduceMotion: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 204.dp,
) {
    val accent = LocalRewireAccent.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val duration = if (reduceMotion) 0 else TahmidxMotion.standard
    val neutralFill = glassSurfaceColor(stronger = true)
    val connectedEdge = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.06f)),
    )
    val neutralEdge = glassBorderBrush()
    val container by animateColorAsState(
        targetValue = when (status) {
            ConnectionStatus.Connected -> accent.fill
            ConnectionStatus.Connecting -> neutralFill
            ConnectionStatus.Error -> scheme.surfaceVariant.copy(alpha = 0.92f)
            ConnectionStatus.Disconnected -> neutralFill
        },
        animationSpec = tween(duration),
        label = "power container",
    )
    val content by animateColorAsState(
        targetValue = when (status) {
            ConnectionStatus.Connected -> accent.onFill
            ConnectionStatus.Connecting, ConnectionStatus.Disconnected -> scheme.onSurface
            ConnectionStatus.Error -> scheme.error
        },
        animationSpec = tween(duration),
        label = "power content",
    )
    val ringAccent by animateColorAsState(
        targetValue = when (status) {
            ConnectionStatus.Connected -> accent.fill.copy(alpha = 0.70f)
            ConnectionStatus.Error -> scheme.error.copy(alpha = 0.62f)
            else -> scheme.outline.copy(alpha = 0.55f)
        },
        animationSpec = tween(duration),
        label = "radial ring",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.955f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else TahmidxMotion.quick),
        label = "power press scale",
    )
    val performClick = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    val discSize = diameter * 0.64f
    val discBorder = if (status == ConnectionStatus.Connected) connectedEdge else neutralEdge

    Box(
        modifier = modifier
            .size(diameter)
            .alpha(if (enabled) 1f else 0.55f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = title,
                onClick = performClick,
            )
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "$title. $supporting"
                if (enabled) {
                    onClick(label = title) {
                        performClick()
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val radius = size.minDimension / 2f
            val graphite = scheme.outlineVariant.copy(alpha = 0.50f)
            val tickColor = scheme.onSurfaceVariant.copy(
                alpha = if (status == ConnectionStatus.Connected) 0.42f else 0.26f,
            )

            // Outer hairline bezel and 60 balanced radial marks.
            drawCircle(
                color = graphite,
                radius = radius * 0.955f,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )
            for (index in 0 until 60) {
                val angle = Math.toRadians(index * 6.0 - 90.0)
                val major = index % 5 == 0
                val inner = radius * if (major) 0.835f else 0.875f
                val outer = radius * 0.918f
                drawLine(
                    color = tickColor,
                    start = androidx.compose.ui.geometry.Offset(
                        c.x + cos(angle).toFloat() * inner,
                        c.y + sin(angle).toFloat() * inner,
                    ),
                    end = androidx.compose.ui.geometry.Offset(
                        c.x + cos(angle).toFloat() * outer,
                        c.y + sin(angle).toFloat() * outer,
                    ),
                    strokeWidth = if (major) 1.4.dp.toPx() else 0.75.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // Mid graphite ring; tight around the disc for a precision bezel.
            drawCircle(
                color = graphite.copy(alpha = 0.85f),
                radius = radius * 0.735f,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )
            // Selective state ring: graphite idle, Electric Lime connected,
            // restrained error tint for failed state.
            drawCircle(
                color = ringAccent,
                radius = radius * 0.705f,
                center = c,
                style = Stroke(width = 1.4.dp.toPx()),
            )
        }

        Box(
            modifier = Modifier
                .size(discSize)
                .shadow(
                    elevation = if (status == ConnectionStatus.Connected) 7.dp else 4.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = glassShadowColor(),
                    spotColor = glassShadowColor(),
                )
                .clip(CircleShape)
                .background(container, CircleShape)
                .border(BorderStroke(1.dp, discBorder), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (status == ConnectionStatus.Connecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(discSize * 0.28f),
                    color = accent.content,
                    strokeWidth = 2.6.dp,
                    trackColor = scheme.outlineVariant.copy(alpha = 0.45f),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_power),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(discSize * 0.36f),
                )
            }
        }
    }
}

/**
 * Consistent flag glyph without the heavy gray circle background. Uses the
 * platform emoji flag at a controlled optical size with a compact monogram
 * fallback when the flag is unavailable.
 */
@Composable
fun CountryFlagBadge(
    code: String,
    countryName: String,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
) {
    val flag = CountryFlags.emoji(code)
    val flagFontSize = with(androidx.compose.ui.platform.LocalDensity.current) {
        (size * 0.62f).toSp()
    }
    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) { contentDescription = countryName },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (flag != null) {
            Text(
                text = flag,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = flagFontSize, lineHeight = flagFontSize),
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            Text(
                text = code.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Location row: Automatic mode or actual selected/active server, with chevron. */
@Composable
fun LocationSelectorCard(
    server: CatalogServer?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    automatic: Boolean = false,
) {
    RewireCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = TahmidxSpacing.md, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (server != null) {
                CountryFlagBadge(server.country.code, server.country.name, size = 40.dp)
            } else {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_nav_globe),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(TahmidxSpacing.sm))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = when {
                        server == null && automatic -> "Automatic"
                        server == null -> "Choose location"
                        else -> server.country.name
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        server == null && automatic -> "Random eligible server each connection"
                        server == null -> "Select a VPN server"
                        automatic -> "Automatic · ${server.name} · ${server.protocol.uppercase()}"
                        else -> "${server.name} · ${server.protocol.uppercase()}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (server != null && !server.connectionAvailable) {
                Text(
                    text = "Maintenance",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(TahmidxSpacing.xs))
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Elegant server row: flag, name, protocol/location/latency/status, selected
 * accent indicator, monochrome favorite star and a direct connect action.
 */
@Composable
fun ServerCard(
    server: CatalogServer,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    connected: Boolean = false,
    favorite: Boolean = false,
    latencyMs: Long? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onConnect: (() -> Unit)? = null,
) {
    val accent = LocalRewireAccent.current
    val active = selected || connected
    val available = server.connectionAvailable
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (available) 1f else 0.55f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f) else Color.Transparent)
            .clickable(
                enabled = available,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = buildString {
                    append(server.country.name).append(", ").append(server.name)
                    append(", ").append(server.availability)
                    if (latencyMs != null) append(", ").append(latencyMs).append(" milliseconds")
                    if (favorite) append(", favorite")
                    if (connected) append(", connected") else if (selected) append(", selected")
                }
            }
            .padding(start = 4.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CountryFlagBadge(server.country.code, server.country.name, size = 28.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (active) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent.fill),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = server.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = buildString {
                    append(server.protocol.uppercase()).append(" · ").append(server.country.name)
                    if (latencyMs != null) append(" · ").append(latencyMs).append(" ms")
                    if (!available) append(" · Maintenance")
                    if (connected) append(" · Connected")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (connected) accent.content else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onToggleFavorite != null) {
            IconButton(
                onClick = onToggleFavorite,
                enabled = available,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(if (favorite) R.drawable.ic_star_filled else R.drawable.ic_star),
                    contentDescription = if (favorite) "Remove ${server.name} from favorites" else "Add ${server.name} to favorites",
                    tint = if (favorite) accent.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        if (onConnect != null) {
            if (connected) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = "Connected to ${server.name}",
                        tint = accent.content,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = onConnect,
                    enabled = available,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_power),
                        contentDescription = "Connect to ${server.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** Flat country header row with subtle chevron rotation. */
@Composable
fun CountryAccordionHeader(
    countryName: String,
    countryCode: String,
    count: Int,
    expanded: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else TahmidxMotion.quick),
        label = "country chevron",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "$countryName, $count servers, " +
                    if (expanded) "expanded" else "collapsed"
            }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CountryFlagBadge(countryCode, countryName, size = 28.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = countryName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (count == 1) "1 server" else "$count servers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp).rotate(rotation),
        )
    }
}

/** Static low-cost skeleton placeholders; no continuous shimmer animation. */
@Composable
fun SkeletonServerCard(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {}
        Spacer(Modifier.width(TahmidxSpacing.sm))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs)) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.45f).height(12.dp),
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {}
            Surface(
                modifier = Modifier.fillMaxWidth(0.28f).height(9.dp),
                shape = RoundedCornerShape(5.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {}
        }
    }
}
