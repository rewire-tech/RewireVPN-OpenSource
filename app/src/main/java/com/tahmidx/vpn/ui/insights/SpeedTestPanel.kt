package com.tahmidx.vpn.ui.insights

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.speedtest.NetworkPath
import com.tahmidx.vpn.data.speedtest.SpeedTestResult
import com.tahmidx.vpn.data.speedtest.SpeedTestStage
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.components.RewireGlassDialog
import com.tahmidx.vpn.ui.components.RewireOutlinedButton
import com.tahmidx.vpn.ui.components.RewirePrimaryButton
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.LocalRewireChartColors
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import com.tahmidx.vpn.vpn.VpnConnectionState
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SpeedTestPanel(
    state: SpeedTestUiState,
    reduceMotion: Boolean,
    connectionState: VpnConnectionState,
    activeServer: CatalogServer?,
    onStart: (vpnConnected: Boolean, serverId: Long?, serverLocation: String?) -> Unit,
    onConfirmMobileData: () -> Unit,
    onDismissMobileData: () -> Unit,
    onCancel: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val chartColors = LocalRewireChartColors.current
    val vpnConnected = connectionState is VpnConnectionState.Connected
    val serverLocation = activeServer?.let { "${it.country.name} · ${it.name}" }
    val activeResult = state.lastResult

    if (state.pendingMobileData) {
        RewireGlassDialog(
            onDismissRequest = onDismissMobileData,
            title = "Mobile data warning",
            confirmButton = {
                RewirePrimaryButton(text = "Continue test", onClick = onConfirmMobileData)
            },
            dismissButton = {
                TextButton(onClick = onDismissMobileData) {
                    Text("Cancel", color = secondary)
                }
            },
            content = {
                Text(
                    text = "You are on mobile data. One speed test can use up to about " +
                        String.format(Locale.ROOT, "%.0f", state.pendingEstimatedMegabytes) +
                        " MB. Connect to Wi-Fi or continue deliberately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                )
            },
        )
    }

    val running = state.running
    val stage = state.stage
    val downloadMbps = if (running) state.liveMbps else activeResult?.downloadMbps ?: 0.0
    val scaleMax = niceScale(
        maxOf(
            downloadMbps,
            activeResult?.downloadMbps ?: 0.0,
            activeResult?.uploadMbps ?: 0.0,
        ),
    )
    val progressTarget = if (!running && activeResult == null) 0f else (downloadMbps / scaleMax).toFloat().coerceIn(0f, 1f)
    val arcProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(if (reduceMotion) 0 else 160),
        label = "speed instrument progress",
    )
    val arcColor = when {
        running && stage == SpeedTestStage.UPLOAD -> chartColors.upload
        running && (stage == SpeedTestStage.PATH || stage == SpeedTestStage.LATENCY) -> MaterialTheme.colorScheme.outline
        running -> accent.fill
        activeResult != null -> accent.fill
        else -> accent.fill
    }
    val pathLabel = when {
        running -> networkPathLabel(vpnConnected, state.path, serverLocation)
        else -> networkPathLabel(vpnConnected, null, serverLocation)
    }
    val phaseLabel = when {
        running -> when (stage) {
            SpeedTestStage.PATH -> "CHECKING PATH"
            SpeedTestStage.LATENCY -> "LATENCY"
            SpeedTestStage.DOWNLOAD -> "DOWNLOAD"
            SpeedTestStage.UPLOAD -> "UPLOAD"
            SpeedTestStage.DONE -> "COMPLETE"
            null -> "TESTING"
        }
        activeResult != null -> "DOWNLOAD"
        else -> "READY"
    }
    val valueText = when {
        running && (stage == SpeedTestStage.PATH || stage == SpeedTestStage.LATENCY) -> "—"
        running -> String.format(Locale.ROOT, "%.1f", downloadMbps)
        activeResult != null -> String.format(Locale.ROOT, "%.1f", activeResult.downloadMbps)
        else -> "0.0"
    }
    val caption: String? = when {
        running -> when (stage) {
            SpeedTestStage.PATH -> "Verifying the active network path…"
            SpeedTestStage.LATENCY -> "Measuring HTTPS round-trip time…"
            SpeedTestStage.DOWNLOAD -> "Measuring download… ${(state.progress * 100).toInt()}%"
            SpeedTestStage.UPLOAD -> "Measuring upload… ${(state.progress * 100).toInt()}%"
            else -> "Finishing…"
        }
        state.message != null -> state.message
        activeResult != null -> null
        else -> null
    }
    val captionIsError = !running && state.message?.contains("failed", ignoreCase = true) == true
    val showContextRow = running || activeResult == null

    Column(Modifier.fillMaxWidth()) {
        // While a test runs (or before any result exists), show the current
        // path context. A saved result carries its own verified path details.
        if (showContextRow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_speed),
                    contentDescription = null,
                    tint = secondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "NETWORK PATH",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                        color = secondary,
                    )
                    Text(
                        text = pathLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pathLabel.contains("split tunnelling")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tablet = maxWidth >= 720.dp
            if (tablet) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = TahmidxSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(0.48f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SpeedInstrument(
                            valueText = valueText,
                            phaseLabel = phaseLabel,
                            scaleMaxMbps = scaleMax,
                            progress = arcProgress,
                            arcColor = arcColor,
                            running = running,
                            sizeDp = 272,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Scale 0–${formatScale(scaleMax)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondary,
                        )
                        if (caption != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = caption,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (captionIsError) MaterialTheme.colorScheme.error else secondary,
                            )
                        }
                    }
                    Column(Modifier.weight(0.52f)) {
                        ActionBlock(
                            running = running,
                            accent = accent,
                            buttonWidth = 300.dp,
                            onStart = { onStart(vpnConnected, activeServer?.id, serverLocation) },
                            onCancel = onCancel,
                        )
                        if (activeResult != null && !running) {
                            Spacer(Modifier.height(20.dp))
                            RewireDivider(startInset = 0)
                            Spacer(Modifier.height(16.dp))
                            ResultBlock(result = activeResult, chartColors = chartColors)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = TahmidxSpacing.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SpeedInstrument(
                        valueText = valueText,
                        phaseLabel = phaseLabel,
                        scaleMaxMbps = scaleMax,
                        progress = arcProgress,
                        arcColor = arcColor,
                        running = running,
                        sizeDp = 252,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Scale 0–${formatScale(scaleMax)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondary,
                    )
                    if (caption != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (captionIsError) MaterialTheme.colorScheme.error else secondary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    ActionBlock(
                        running = running,
                        accent = accent,
                        onStart = { onStart(vpnConnected, activeServer?.id, serverLocation) },
                        onCancel = onCancel,
                    )
                    if (activeResult != null && !running) {
                        Spacer(Modifier.height(14.dp))
                        RewireDivider(startInset = 0)
                        Spacer(Modifier.height(12.dp))
                        ResultBlock(result = activeResult, chartColors = chartColors)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionBlock(
    running: Boolean,
    accent: com.tahmidx.vpn.ui.theme.RewireAccentColors,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    buttonWidth: androidx.compose.ui.unit.Dp? = null,
) {
    val buttonModifier = if (buttonWidth != null) Modifier.width(buttonWidth) else Modifier.fillMaxWidth()
    Column(
        modifier = if (buttonWidth != null) Modifier.width(buttonWidth) else Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (running) {
            RewireOutlinedButton(
                text = "Cancel test",
                onClick = onCancel,
                modifier = buttonModifier,
            )
        } else {
            RewirePrimaryButton(
                text = "Start test",
                onClick = onStart,
                modifier = buttonModifier,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Up to ~15 MB per test · runs only when you tap Start",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultBlock(
    result: SpeedTestResult,
    chartColors: com.tahmidx.vpn.ui.theme.RewireChartColors,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProminentResult(
                label = "Download",
                value = String.format(Locale.ROOT, "%.1f", result.downloadMbps),
                dotColor = chartColors.download,
                modifier = Modifier.weight(1f),
            )
            ProminentResult(
                label = "Upload",
                value = String.format(Locale.ROOT, "%.1f", result.uploadMbps),
                dotColor = chartColors.upload,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SecondaryResult("Latency", String.format(Locale.ROOT, "%.1f ms", result.latencyMs))
            SecondaryResult("Jitter", String.format(Locale.ROOT, "%.1f ms", result.jitterMs))
        }
        Spacer(Modifier.height(10.dp))
        RewireDivider(startInset = 0)
        Spacer(Modifier.height(8.dp))
        Text(
            text = buildString {
                append(resultPathLabel(result))
                append(" · ").append(result.endpoint)
                if (result.exitIp != null) append(" · exit ").append(result.exitIp)
            },
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = secondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = formatTimestamp(result.timestampEpochMs),
            style = MaterialTheme.typography.labelSmall,
            color = secondary,
        )
    }
}

@Composable
private fun ProminentResult(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(7.dp)) { drawCircle(color = dotColor) }
            Spacer(Modifier.width(6.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall.copy(
                fontFeatureSettings = "tnum",
                fontSize = 34.sp,
                lineHeight = 38.sp,
            ),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Mbps",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SecondaryResult(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SpeedInstrument(
    valueText: String,
    phaseLabel: String,
    scaleMaxMbps: Double,
    progress: Float,
    arcColor: Color,
    running: Boolean,
    sizeDp: Int,
) {
    val accent = LocalRewireAccent.current
    val scheme = MaterialTheme.colorScheme
    val secondary = scheme.onSurfaceVariant
    val trackColor = scheme.outlineVariant.copy(alpha = 0.65f)
    val tickColor = scheme.onSurfaceVariant.copy(alpha = 0.55f)
    val labelStyle = remember(secondary) {
        TextStyle(
            fontSize = 10.sp,
            color = secondary,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        )
    }
    val textMeasurer = rememberTextMeasurer()
    val tickLabels = remember(scaleMaxMbps) {
        (0..4).map { fraction ->
            val value = scaleMaxMbps * fraction / 4.0
            formatScaleTick(value)
        }
    }
    val measuredLabels = remember(tickLabels, labelStyle) {
        tickLabels.map { textMeasurer.measure(AnnotatedString(it), labelStyle) }
    }
    val startAngle = 140f
    val sweep = 260f
    val description = "Speed instrument, $phaseLabel, ${valueText} megabits per second, scale 0 to ${formatScale(scaleMaxMbps)}"

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val radius = size.minDimension * 0.365f
            val stroke = 8.dp.toPx()

            // Inner hairline instrument ring.
            drawCircle(
                color = trackColor.copy(alpha = 0.45f),
                radius = radius * 0.64f,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )
            // Scale track arc.
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(c.x - radius, c.y - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Major and minor precision ticks inside the arc.
            for (index in 0..40) {
                val fraction = index / 40f
                val angle = Math.toRadians((startAngle + sweep * fraction).toDouble())
                val major = index % 4 == 0
                val inner = radius - if (major) 13.dp.toPx() else 7.dp.toPx()
                val outer = radius - 3.dp.toPx()
                drawLine(
                    color = tickColor,
                    start = Offset(c.x + cos(angle).toFloat() * inner, c.y + sin(angle).toFloat() * inner),
                    end = Offset(c.x + cos(angle).toFloat() * outer, c.y + sin(angle).toFloat() * outer),
                    strokeWidth = if (major) 1.4.dp.toPx() else 0.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // Numeric scale labels around the outer arc.
            measuredLabels.forEachIndexed { index, layout ->
                val fraction = index / 4f
                val angle = Math.toRadians((startAngle + sweep * fraction).toDouble())
                val labelRadius = radius + 19.dp.toPx()
                val px = c.x + cos(angle).toFloat() * labelRadius
                val py = c.y + sin(angle).toFloat() * labelRadius
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(px - layout.size.width / 2f, py - layout.size.height / 2f),
                )
            }
            // Measured progress arc.
            val clamped = progress.coerceIn(0f, 1f)
            if (clamped > 0.002f) {
                drawArc(
                    color = arcColor,
                    startAngle = startAngle,
                    sweepAngle = sweep * clamped,
                    useCenter = false,
                    topLeft = Offset(c.x - radius, c.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // Rim indicator only: never crosses the central measurement text.
                val markerAngle = Math.toRadians((startAngle + sweep * clamped).toDouble())
                val markerRadius = radius
                val marker = Offset(
                    c.x + cos(markerAngle).toFloat() * markerRadius,
                    c.y + sin(markerAngle).toFloat() * markerRadius,
                )
                drawCircle(color = arcColor, radius = 4.dp.toPx(), center = marker)
                val outward = Offset(
                    c.x + cos(markerAngle).toFloat() * (markerRadius + 5.dp.toPx()),
                    c.y + sin(markerAngle).toFloat() * (markerRadius + 5.dp.toPx()),
                )
                drawLine(
                    color = arcColor,
                    start = marker,
                    end = outward,
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            } else {
                val zeroAngle = Math.toRadians(startAngle.toDouble())
                drawCircle(
                    color = if (running) arcColor else scheme.outline,
                    radius = 2.5.dp.toPx(),
                    center = Offset(
                        c.x + cos(zeroAngle).toFloat() * radius,
                        c.y + sin(zeroAngle).toFloat() * radius,
                    ),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = if (running) accent.content else secondary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 42.sp,
                    lineHeight = 46.sp,
                ),
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = "Mbps",
                style = MaterialTheme.typography.labelMedium,
                color = secondary,
            )
        }
    }
}

private fun niceScale(value: Double): Double = when {
    value <= 20.0 -> 20.0
    value <= 50.0 -> 50.0
    value <= 100.0 -> 100.0
    value <= 250.0 -> 250.0
    value <= 500.0 -> 500.0
    value <= 1000.0 -> 1000.0
    else -> kotlin.math.ceil(value / 1000.0) * 1000.0
}

private fun formatScale(value: Double): String =
    if (value >= 1000) "${(value / 1000).toInt()} Gbps" else "${value.toLong()} Mbps"

private fun formatScaleTick(value: Double): String = when {
    value == 0.0 -> "0"
    value >= 100 -> value.toLong().toString()
    value == value.toLong().toDouble() -> value.toLong().toString()
    else -> String.format(Locale.ROOT, "%.1f", value)
}

private fun networkPathLabel(vpnConnected: Boolean, path: NetworkPath?, serverLocation: String?): String = when {
    !vpnConnected -> "Direct connection · VPN off"
    path == NetworkPath.VPN -> "Via VPN tunnel · ${serverLocation ?: "connected server"}"
    path == NetworkPath.SPLIT_BYPASS -> "Direct path · split tunnelling bypasses this app"
    path == NetworkPath.DIRECT -> "Direct path · VPN connected"
    path == NetworkPath.UNVERIFIED -> "VPN connected · path could not be verified"
    else -> "VPN connected · path will be verified before testing"
}

private fun resultPathLabel(result: SpeedTestResult): String = when (result.networkPath) {
    NetworkPath.VPN -> "Via VPN" + (result.vpnServerLocation?.let { " · $it" } ?: "")
    NetworkPath.SPLIT_BYPASS -> "Direct (split tunnel bypass) · VPN on"
    NetworkPath.DIRECT -> if (result.vpnConnected) "Direct (VPN on)" else "Direct"
    NetworkPath.UNVERIFIED -> "VPN on · path unverified"
}

private fun formatTimestamp(epochMs: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs))
