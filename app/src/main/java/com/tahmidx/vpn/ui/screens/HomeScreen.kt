package com.tahmidx.vpn.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.AppConfig
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.MetricFormat
import com.tahmidx.vpn.data.ServerSelectionMode
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.ui.branding.BrandLogo
import com.tahmidx.vpn.ui.catalog.LoadState
import com.tahmidx.vpn.ui.components.ConnectionHero
import com.tahmidx.vpn.ui.components.CountryFlags
import com.tahmidx.vpn.ui.components.HomeProtectionControls
import com.tahmidx.vpn.ui.components.LiveTrafficChart
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.profile.ProfilePreparationState
import com.tahmidx.vpn.ui.stats.VpnStatsUiState
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.LocalRewireChartColors
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import com.tahmidx.vpn.vpn.VpnConnectionState

/**
 * Home — flagship connection instrument.
 *
 * An open, editorial composition rather than a stack of cards: compact brand
 * header, open server selector, status/session line, precision radial control
 * sitting directly on the canvas, compact live traffic strip and tabular
 * download/upload metrics, followed by quiet flat protection controls.
 * Tablets use an intentional two-column composition.
 */
@Composable
fun HomeScreen(
    selectedServer: CatalogServer?,
    selectionMode: ServerSelectionMode,
    config: LoadState<AppConfig>,
    reduceMotion: Boolean,
    preparation: ProfilePreparationState,
    connectionState: VpnConnectionState,
    canConnect: Boolean,
    switching: Boolean,
    rememberedServerMessage: String?,
    stats: VpnStatsUiState,
    appName: String,
    protection: PrivacyPreferences,
    onAdBlockingChange: (Boolean) -> Unit,
    onOpenDns: () -> Unit,
    onOpenSplit: () -> Unit,
    onLocationClick: () -> Unit,
    onRetryPreparation: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRetryCatalog: () -> Unit,
    contentPadding: PaddingValues,
) {
    val accent = LocalRewireAccent.current
    val automatic = selectionMode == ServerSelectionMode.AUTO
    val active = connectionState is VpnConnectionState.Connected ||
        connectionState is VpnConnectionState.Connecting ||
        connectionState is VpnConnectionState.Reconnecting ||
        connectionState is VpnConnectionState.Preparing ||
        connectionState is VpnConnectionState.Disconnecting
    val connected = connectionState is VpnConnectionState.Connected

    val displayTitle = when {
        switching -> "Switching"
        connected -> "Connected"
        connectionState is VpnConnectionState.Connecting -> "Connecting"
        connectionState is VpnConnectionState.Reconnecting -> "Reconnecting"
        connectionState is VpnConnectionState.Preparing -> "Preparing"
        connectionState is VpnConnectionState.Disconnecting -> "Disconnecting"
        connectionState is VpnConnectionState.Error -> "Connection failed"
        else -> "Not connected"
    }

    val supportingLine = when {
        switching -> "Moving to ${selectedServer?.name ?: "the new server"}…"
        connected -> "Your traffic is protected."
        connectionState is VpnConnectionState.Connecting -> when {
            automatic && selectedServer != null ->
                "Connecting to ${selectedServer.country.name} · ${selectedServer.name}"
            automatic -> "Choosing an eligible server…"
            else -> "Securing your connection…"
        }
        connectionState is VpnConnectionState.Preparing -> "Securing your connection…"
        connectionState is VpnConnectionState.Reconnecting -> if (connectionState.attempt == 0) {
            "Network changed. Reconnecting…"
        } else {
            "Reconnecting (attempt ${connectionState.attempt})…"
        }
        connectionState is VpnConnectionState.Disconnecting -> "Disconnecting…"
        connectionState is VpnConnectionState.Error -> connectionState.message
        canConnect -> if (automatic) {
            "Tap the power control to connect through a random eligible server."
        } else {
            "Tap the power control to connect."
        }
        preparation is ProfilePreparationState.Loading -> "Preparing server…"
        !automatic && selectedServer == null -> "Choose a server to get started."
        else -> "Preparing server…"
    }

    val heroActionTitle = when {
        switching -> "Switching"
        connected -> "Disconnect"
        connectionState is VpnConnectionState.Error -> if (canConnect) "Reconnect" else "Retry"
        else -> "Connect"
    }
    val heroEnabled = !switching &&
        connectionState !is VpnConnectionState.Disconnecting &&
        (active || canConnect)
    val statusColor = when {
        connectionState is VpnConnectionState.Error -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val supportingColor = if (connectionState is VpnConnectionState.Error) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val heroStatus = when {
        switching || connectionState is VpnConnectionState.Connecting ||
            connectionState is VpnConnectionState.Reconnecting ||
            connectionState is VpnConnectionState.Preparing ||
            connectionState is VpnConnectionState.Disconnecting -> com.tahmidx.vpn.ui.model.ConnectionStatus.Connecting
        connected -> com.tahmidx.vpn.ui.model.ConnectionStatus.Connected
        connectionState is VpnConnectionState.Error -> com.tahmidx.vpn.ui.model.ConnectionStatus.Error
        else -> com.tahmidx.vpn.ui.model.ConnectionStatus.Disconnected
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val tablet = maxWidth >= 760.dp
        val horizontal = if (tablet) 32.dp else 20.dp
        val maxContent = if (tablet) 1040.dp else 560.dp
        Box(
            modifier = Modifier.widthIn(max = maxContent).fillMaxSize(),
            contentAlignment = if (tablet) Alignment.Center else Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = horizontal),
        ) {
            Spacer(Modifier.height(4.dp))

            // Compact brand bar.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandLogo(size = 28.dp)
                Spacer(Modifier.width(9.dp))
                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(6.dp))
            RewireDivider(startInset = 0)
            Spacer(Modifier.height(6.dp))

            if (tablet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                ) {
                    Column(modifier = Modifier.weight(0.47f)) {
                        ServerSelectorRow(
                            server = selectedServer,
                            automatic = automatic,
                            onClick = onLocationClick,
                        )
                        Spacer(Modifier.height(14.dp))
                        StatusBlock(
                            title = displayTitle,
                            supporting = supportingLine,
                            durationLabel = if (connected) MetricFormat.duration(stats.sessionSeconds) else null,
                            statusColor = statusColor,
                            supportingColor = supportingColor,
                            connected = connected,
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            ConnectionHero(
                                status = heroStatus,
                                title = heroActionTitle,
                                supporting = supportingLine,
                                reduceMotion = reduceMotion,
                                enabled = heroEnabled,
                                diameter = 212.dp,
                                onClick = {
                                    if (active && connectionState !is VpnConnectionState.Disconnecting) {
                                        onDisconnect()
                                    } else {
                                        onConnect()
                                    }
                                },
                            )
                        }
                        if (preparation is ProfilePreparationState.Error && !automatic) {
                            SupportingError(preparation.message, onRetryPreparation)
                        }
                        if (config is LoadState.Error) {
                            SupportingError(config.message, onRetryCatalog)
                        }
                        if (rememberedServerMessage != null) {
                            Text(
                                text = rememberedServerMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(0.53f)) {
                        SectionCaption("Live traffic")
                        Spacer(Modifier.height(4.dp))
                        TrafficSection(stats = stats, connected = connected)
                        Spacer(Modifier.height(16.dp))
                        HomeProtectionControls(
                            preferences = protection,
                            connectionState = connectionState,
                            onAdBlockingChange = onAdBlockingChange,
                            onOpenDns = onOpenDns,
                            onOpenSplit = onOpenSplit,
                        )
                    }
                }
            } else {
                ServerSelectorRow(
                    server = selectedServer,
                    automatic = automatic,
                    onClick = onLocationClick,
                )
                Spacer(Modifier.height(8.dp))
                StatusBlock(
                    title = displayTitle,
                    supporting = supportingLine,
                    durationLabel = if (connected) MetricFormat.duration(stats.sessionSeconds) else null,
                    statusColor = statusColor,
                    supportingColor = supportingColor,
                    connected = connected,
                )
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ConnectionHero(
                        status = heroStatus,
                        title = heroActionTitle,
                        supporting = supportingLine,
                        reduceMotion = reduceMotion,
                        enabled = heroEnabled,
                        diameter = 196.dp,
                        onClick = {
                            if (active && connectionState !is VpnConnectionState.Disconnecting) {
                                onDisconnect()
                            } else {
                                onConnect()
                            }
                        },
                    )
                }
                if (preparation is ProfilePreparationState.Error && !automatic) {
                    SupportingError(preparation.message, onRetryPreparation)
                }
                if (config is LoadState.Error) {
                    SupportingError(config.message, onRetryCatalog)
                }
                if (rememberedServerMessage != null) {
                    Text(
                        text = rememberedServerMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                RewireDivider(startInset = 0)
                Spacer(Modifier.height(8.dp))
                SectionCaption("Live traffic")
                Spacer(Modifier.height(2.dp))
                TrafficSection(stats = stats, connected = connected)
                Spacer(Modifier.height(8.dp))
                HomeProtectionControls(
                    preferences = protection,
                    connectionState = connectionState,
                    onAdBlockingChange = onAdBlockingChange,
                    onOpenDns = onOpenDns,
                    onOpenSplit = onOpenSplit,
                )
            }

            Spacer(Modifier.height(TahmidxSpacing.lg))
        }
        }
    }
}

@Composable
private fun SectionCaption(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ServerSelectorRow(
    server: CatalogServer?,
    automatic: Boolean,
    onClick: () -> Unit,
) {
    val flag = server?.let { CountryFlags.emoji(it.country.code) }
    val title = when {
        server != null -> server.country.name
        automatic -> "Automatic"
        else -> "Choose location"
    }
    val subtitle = when {
        server != null && automatic -> "Automatic · ${server.name} · ${server.protocol.uppercase()}"
        server != null -> "${server.name} · ${server.protocol.uppercase()}"
        automatic -> "Random eligible server"
        else -> "Select a VPN server"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(30.dp), contentAlignment = Alignment.CenterStart) {
            if (flag != null) {
                Text(text = flag, style = MaterialTheme.typography.titleLarge)
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_nav_globe),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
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
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun StatusBlock(
    title: String,
    supporting: String,
    durationLabel: String?,
    statusColor: Color,
    supportingColor: Color,
    connected: Boolean,
) {
    val accent = LocalRewireAccent.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (connected) {
                    Canvas(Modifier.size(7.dp)) {
                        drawCircle(color = accent.fill)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = supportingColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (durationLabel != null) {
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = durationLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "SESSION",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrafficSection(
    stats: VpnStatsUiState,
    connected: Boolean,
) {
    val chartColors = LocalRewireChartColors.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.md),
        ) {
            RateMetric(
                label = "Download",
                value = if (connected) MetricFormat.bytesPerSecond(stats.downloadBytesPerSecond) else "—",
                total = if (connected) MetricFormat.bytes(stats.totalRxBytes) else null,
                tint = chartColors.download,
                modifier = Modifier.weight(1f),
            )
            RateMetric(
                label = "Upload",
                value = if (connected) MetricFormat.bytesPerSecond(stats.uploadBytesPerSecond) else "—",
                total = if (connected) MetricFormat.bytes(stats.totalTxBytes) else null,
                tint = chartColors.upload,
                modifier = Modifier.weight(1f),
            )
        }
        if (connected) {
            Spacer(Modifier.height(4.dp))
            LiveTrafficChart(history = stats.history)
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LineLegend("Download", chartColors.download, dashed = false)
                LineLegend("Upload", chartColors.upload, dashed = true)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "60 s",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = buildString {
                    append("Exit IP ")
                    append(
                        when {
                            stats.publicIp != null -> stats.publicIp
                            stats.ipChecked -> "unavailable"
                            else -> "checking…"
                        },
                    )
                    if (stats.pingMs != null) append("  ·  HTTPS ${stats.pingMs} ms")
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Live tunnel throughput appears here while connected.",
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }
    }
}

@Composable
private fun RateMetric(
    label: String,
    value: String,
    total: String?,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(7.dp)) { drawCircle(color = tint) }
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (total != null) {
            Text(
                text = total,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LineLegend(label: String, color: Color, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 16.dp, height = 8.dp)) {
            drawLine(
                color = color,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null,
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SupportingError(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
            Text("Retry", style = MaterialTheme.typography.labelMedium)
        }
    }
}
