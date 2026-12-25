package com.tahmidx.vpn.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.MetricFormat
import com.tahmidx.vpn.data.usage.UsageAggregator
import com.tahmidx.vpn.data.usage.UsageLedger
import com.tahmidx.vpn.data.usage.UsagePeriod
import com.tahmidx.vpn.data.usage.UsageSummary
import com.tahmidx.vpn.data.usage.UsageTotals
import com.tahmidx.vpn.ui.components.EmptyState
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.components.RewireGlassDialog
import com.tahmidx.vpn.ui.components.RewirePrimaryButton
import com.tahmidx.vpn.ui.components.UsageDailyBarChart
import com.tahmidx.vpn.ui.stats.VpnStatsUiState
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.LocalRewireChartColors
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import com.tahmidx.vpn.vpn.VpnConnectionState
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Editorial data-usage view. Open layout: large total, paired breakdown,
 * period tabs, paired bar chart with labeled axes, flat per-server rows and a
 * quiet reset action. No nested cards or redundant trend graph.
 */
@Composable
fun UsagePanel(
    ledger: UsageLedger,
    stats: VpnStatsUiState,
    connectionState: VpnConnectionState,
    catalogServers: List<CatalogServer>,
    onResetHistory: () -> Unit,
    reduceMotion: Boolean,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val chartColors = LocalRewireChartColors.current
    var periodName by rememberSaveable { mutableStateOf(UsagePeriod.CURRENT_SESSION.name) }
    val period = UsagePeriod.entries.firstOrNull { it.name == periodName } ?: UsagePeriod.CURRENT_SESSION
    var confirmReset by remember { mutableStateOf(false) }

    if (confirmReset) {
        RewireGlassDialog(
            onDismissRequest = { confirmReset = false },
            title = "Reset usage history?",
            confirmButton = {
                RewirePrimaryButton(
                    text = "Reset history",
                    onClick = {
                        confirmReset = false
                        onResetHistory()
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel", color = secondary)
                }
            },
            content = {
                Text(
                    text = "This permanently clears locally stored VPN traffic totals, connected duration and per-server usage. Current connection statistics are not affected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                )
            },
        )
    }

    val connected = connectionState is VpnConnectionState.Connected
    val liveUsage = if (connected) {
        UsageTotals(
            rxBytes = stats.totalRxBytes ?: 0L,
            txBytes = stats.totalTxBytes ?: 0L,
            connectedMillis = (stats.sessionSeconds ?: 0L) * 1000L,
        )
    } else {
        UsageTotals()
    }
    val nowMs = System.currentTimeMillis()
    val zone = remember { ZoneId.systemDefault() }
    val summary = remember(
        ledger, period, liveUsage.rxBytes, liveUsage.txBytes, liveUsage.connectedMillis, nowMs / 60_000L,
    ) {
        UsageAggregator.summarize(
            ledger = ledger,
            period = period,
            liveSession = liveUsage,
            nowEpochMillis = nowMs,
            zone = zone,
        )
    }
    val hasAnyData = summary.hasHistoricalData ||
        summary.totals.totalBytes > 0L ||
        summary.totals.connectedMillis > 0L

    Column(Modifier.fillMaxWidth()) {
        UsagePeriodTabs(selected = period, onSelect = { periodName = it.name })

        when {
            period == UsagePeriod.CURRENT_SESSION && !connected -> {
                EmptyState(
                    title = "Not connected",
                    description = "Connect to see the current session. Historical totals remain under Today, 7 days, 30 days and All time.",
                )
            }
            !hasAnyData -> {
                EmptyState(
                    title = "No VPN usage recorded yet",
                    description = "Real tunnel traffic and connected duration appear here after you connect. Usage is stored only on this device.",
                )
            }
            else -> {
                Spacer(Modifier.height(TahmidxSpacing.md))
                val historical = period != UsagePeriod.CURRENT_SESSION
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val tablet = maxWidth >= 720.dp
                    if (tablet && historical) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(36.dp),
                        ) {
                            Column(Modifier.weight(0.38f)) {
                                SummaryBlock(summary, chartColors)
                                Spacer(Modifier.height(24.dp))
                                UsageScopeNote(secondary)
                                ResetAction(
                                    enabled = ledger.total.connectedMillis > 0L || ledger.total.totalBytes > 0L,
                                    onClick = { confirmReset = true },
                                    color = secondary,
                                )
                            }
                            Column(Modifier.weight(0.62f)) {
                                ChartBlock(summary, chartColors, secondary)
                                if (summary.perServer.isNotEmpty()) {
                                    Spacer(Modifier.height(22.dp))
                                    PerServerBlock(summary, catalogServers, secondary)
                                }
                            }
                        }
                    } else if (tablet) {
                        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                            SummaryBlock(summary, chartColors)
                            Spacer(Modifier.height(16.dp))
                            UsageScopeNote(secondary)
                            ResetAction(
                                enabled = ledger.total.connectedMillis > 0L || ledger.total.totalBytes > 0L,
                                onClick = { confirmReset = true },
                                color = secondary,
                            )
                        }
                    } else {
                        Column(Modifier.fillMaxWidth()) {
                            SummaryBlock(summary, chartColors)
                            if (historical) {
                                Spacer(Modifier.height(18.dp))
                                RewireDivider(startInset = 0)
                                Spacer(Modifier.height(14.dp))
                                ChartBlock(summary, chartColors, secondary)
                                if (summary.perServer.isNotEmpty()) {
                                    Spacer(Modifier.height(18.dp))
                                    RewireDivider(startInset = 0)
                                    Spacer(Modifier.height(14.dp))
                                    PerServerBlock(summary, catalogServers, secondary)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            UsageScopeNote(secondary)
                            ResetAction(
                                enabled = ledger.total.connectedMillis > 0L || ledger.total.totalBytes > 0L,
                                onClick = { confirmReset = true },
                                color = secondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsagePeriodTabs(
    selected: UsagePeriod,
    onSelect: (UsagePeriod) -> Unit,
) {
    val accent = LocalRewireAccent.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        UsagePeriod.entries.forEach { option ->
            val active = option == selected
            Column(
                modifier = Modifier
                    .clickable(role = Role.Tab, onClick = { onSelect(option) })
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .height(2.dp)
                        .width(22.dp)
                        .then(Modifier),
                ) {
                    if (active) {
                        Canvas(Modifier.fillMaxWidth().height(2.dp)) {
                            drawRect(color = accent.fill)
                        }
                    }
                }
            }
        }
    }
    RewireDivider(startInset = 0)
}

@Composable
private fun SummaryBlock(
    summary: UsageSummary,
    chartColors: com.tahmidx.vpn.ui.theme.RewireChartColors,
) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = "COMBINED TRAFFIC",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
            color = secondary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = MetricFormat.bytes(summary.totals.totalBytes),
            style = MaterialTheme.typography.displayLarge.copy(
                fontFeatureSettings = "tnum",
                fontSize = 42.sp,
                lineHeight = 46.sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        UsageComparisonBar(
            rxBytes = summary.totals.rxBytes,
            txBytes = summary.totals.txBytes,
            chartColors = chartColors,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BreakdownMetric(
                label = "Download",
                value = MetricFormat.bytes(summary.totals.rxBytes),
                dot = chartColors.download,
                modifier = Modifier.weight(1f),
            )
            BreakdownMetric(
                label = "Upload",
                value = MetricFormat.bytes(summary.totals.txBytes),
                dot = chartColors.upload,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "CONNECTED TIME",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp),
                    color = secondary,
                )
                Text(
                    text = MetricFormat.duration(summary.totals.connectedMillis / 1000L),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ChartBlock(
    summary: UsageSummary,
    chartColors: com.tahmidx.vpn.ui.theme.RewireChartColors,
    secondary: androidx.compose.ui.graphics.Color,
) {
    val peakDay = summary.daily.maxOfOrNull { it.totals.totalBytes } ?: 0L
    val days = summary.daily
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Daily traffic",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Peak ${MetricFormat.bytes(peakDay)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = secondary,
                )
                Text(
                    text = "${days.firstOrNull()?.date?.format(shortDay) ?: ""} – ${days.lastOrNull()?.date?.format(shortDay) ?: ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondary,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        UsageDailyBarChart(days = days.map { it.totals.rxBytes to it.totals.txBytes })
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DotLegend("Download", chartColors.download)
            Spacer(Modifier.width(14.dp))
            DotLegend("Upload", chartColors.upload)
        }
        if (days.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val indices = if (days.size <= 7) {
                    listOf(0, days.size / 2, days.lastIndex).distinct()
                } else {
                    listOf(0, days.size / 3, days.size * 2 / 3, days.lastIndex).distinct()
                }
                indices.forEach { index ->
                    Text(
                        text = days[index].date.format(shortDay),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PerServerBlock(
    summary: UsageSummary,
    catalogServers: List<CatalogServer>,
    secondary: androidx.compose.ui.graphics.Color,
) {
    val labels = remember(catalogServers) {
        catalogServers.associate { it.id to "${it.country.name} · ${it.name}" }
    }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = "PER-SERVER USAGE",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
            color = secondary,
        )
        Spacer(Modifier.height(4.dp))
        summary.perServer.forEachIndexed { index, serverUsage ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = labels[serverUsage.serverId] ?: "Server #${serverUsage.serverId}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${MetricFormat.bytes(serverUsage.totals.rxBytes)} down · " +
                            "${MetricFormat.bytes(serverUsage.totals.txBytes)} up",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = MetricFormat.bytes(serverUsage.totals.totalBytes),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (index != summary.perServer.lastIndex) RewireDivider(startInset = 0)
        }
    }
}

@Composable
private fun UsageScopeNote(secondary: androidx.compose.ui.graphics.Color) {
    Text(
        text = "Measured from the tunnel interface; may differ from device or operator totals. Stored on-device; no browsing history or packet contents are collected.",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
        color = secondary,
    )
}

@Composable
private fun ResetAction(
    enabled: Boolean,
    onClick: () -> Unit,
    color: androidx.compose.ui.graphics.Color,
) {
    if (enabled) {
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Reset usage history",
                style = MaterialTheme.typography.labelMedium,
                color = color,
            )
        }
    }
}

@Composable
private fun UsageComparisonBar(
    rxBytes: Long,
    txBytes: Long,
    chartColors: com.tahmidx.vpn.ui.theme.RewireChartColors,
) {
    val total = (rxBytes + txBytes).coerceAtLeast(1L)
    val rxFraction = (rxBytes.toFloat() / total).coerceIn(0f, 1f)
    Canvas(
        modifier = Modifier.fillMaxWidth().height(7.dp),
    ) {
        drawRoundRect(color = chartColors.track, cornerRadius = CornerRadius(size.height / 2f))
        if (rxBytes + txBytes <= 0L) return@Canvas
        val rxWidth = size.width * rxFraction
        if (rxWidth > 0f) {
            drawRoundRect(
                color = chartColors.download,
                size = Size(rxWidth, size.height),
                cornerRadius = CornerRadius(size.height / 2f),
            )
        }
        if (size.width - rxWidth > 0f) {
            drawRoundRect(
                color = chartColors.upload,
                topLeft = Offset(rxWidth, 0f),
                size = Size(size.width - rxWidth, size.height),
                cornerRadius = CornerRadius(size.height / 2f),
            )
        }
    }
}

@Composable
private fun BreakdownMetric(
    label: String,
    value: String,
    dot: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(7.dp)) { drawCircle(color = dot) }
            Spacer(Modifier.width(6.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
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
    }
}

@Composable
private fun DotLegend(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(7.dp)) { drawCircle(color = color) }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val shortDay: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
