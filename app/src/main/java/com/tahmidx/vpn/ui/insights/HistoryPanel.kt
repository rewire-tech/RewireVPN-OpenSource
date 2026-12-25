package com.tahmidx.vpn.ui.insights

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.speedtest.NetworkPath
import com.tahmidx.vpn.data.speedtest.SpeedTestResult
import com.tahmidx.vpn.ui.components.EmptyState
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.components.RewireGlassDialog
import com.tahmidx.vpn.ui.components.RewireGlassSurface
import com.tahmidx.vpn.ui.components.RewireOutlinedButton
import com.tahmidx.vpn.ui.components.RewirePrimaryButton
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryPanel(
    history: List<SpeedTestResult>,
    onDelete: (String) -> Unit,
    onClear: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    var selected by remember { mutableStateOf<SpeedTestResult?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        RewireGlassDialog(
            onDismissRequest = { confirmClear = false },
            title = "Clear speed test history?",
            confirmButton = {
                RewirePrimaryButton(
                    text = "Clear history",
                    onClick = {
                        confirmClear = false
                        onClear()
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel", color = secondary)
                }
            },
            content = {
                Text(
                    text = "This permanently removes all locally stored speed test results from this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                )
            },
        )
    }

    selected?.let { result ->
        val index = history.indexOfFirst { it.id == result.id }
        val older = history.drop(index + 1).firstOrNull()
        RewireGlassDialog(
            onDismissRequest = { selected = null },
            title = "Speed test details",
            confirmButton = {
                RewirePrimaryButton(text = "Close", onClick = { selected = null })
            },
            content = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = formatTimestamp(result.timestampEpochMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondary,
                    )
                    DetailRow("Download", String.format(Locale.ROOT, "%.1f Mbps", result.downloadMbps))
                    DetailRow("Upload", String.format(Locale.ROOT, "%.1f Mbps", result.uploadMbps))
                    DetailRow("Latency", String.format(Locale.ROOT, "%.1f ms", result.latencyMs))
                    DetailRow("Jitter", String.format(Locale.ROOT, "%.1f ms", result.jitterMs))
                    Spacer(Modifier.height(4.dp))
                    RewireDivider(startInset = 0)
                    Spacer(Modifier.height(4.dp))
                    DetailRow("Endpoint", result.endpoint)
                    DetailRow("Network path", detailPathLabel(result))
                    result.exitIp?.let { DetailRow("Exit IP", it) }
                    DetailRow("VPN status", if (result.vpnConnected) "Connected" else "Disconnected")
                    result.vpnServerLocation?.let { DetailRow("VPN server", it) }
                    Spacer(Modifier.height(6.dp))
                    RewireDivider(startInset = 0)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Comparison with previous test",
                        style = MaterialTheme.typography.labelLarge,
                        color = secondary,
                    )
                    if (older == null) {
                        Text(
                            text = "No earlier test to compare yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondary,
                        )
                    } else {
                        ComparisonRow(
                            label = "Download",
                            delta = result.downloadMbps - older.downloadMbps,
                            unit = "Mbps",
                            higherIsBetter = true,
                        )
                        ComparisonRow(
                            label = "Upload",
                            delta = result.uploadMbps - older.uploadMbps,
                            unit = "Mbps",
                            higherIsBetter = true,
                        )
                        ComparisonRow(
                            label = "Latency",
                            delta = result.latencyMs - older.latencyMs,
                            unit = "ms",
                            higherIsBetter = false,
                        )
                        ComparisonRow(
                            label = "Jitter",
                            delta = result.jitterMs - older.jitterMs,
                            unit = "ms",
                            higherIsBetter = false,
                        )
                        Text(
                            text = "Previous test: ${formatTimestamp(older.timestampEpochMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondary,
                        )
                    }
                }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs)) {
        if (history.isEmpty()) {
            EmptyState(
                title = "No speed tests yet",
                description = "Completed tests are saved locally with their download, upload, latency, jitter and network path.",
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Recent tests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${history.size} saved on this device",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                    )
                }
                TextButton(onClick = { confirmClear = true }) {
                    Text("Clear history", color = secondary, style = MaterialTheme.typography.labelMedium)
                }
            }
            RewireDivider(startInset = 0)
            Column(Modifier.fillMaxWidth()) {
                val shown = history.take(50)
                shown.forEachIndexed { index, result ->
                    HistoryRow(
                        result = result,
                        onClick = { selected = result },
                        onDelete = {
                            onDelete(result.id)
                            if (selected?.id == result.id) selected = null
                        },
                    )
                    if (index != shown.lastIndex) RewireDivider(startInset = 0)
                }
            }
            if (history.size > 50) {
                Text(
                    text = "Showing the 50 most recent tests.",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    result: SpeedTestResult,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(start = 0.dp, end = 0.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = formatTimestamp(result.timestampEpochMs),
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = String.format(Locale.ROOT, "%.1f", result.downloadMbps),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = " down",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                )
                Text(
                    text = "  ·  ",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                )
                Text(
                    text = String.format(Locale.ROOT, "%.1f", result.uploadMbps),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = " up · ${String.format(Locale.ROOT, "%.1f", result.latencyMs)} ms",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (result.networkPath == NetworkPath.VPN && result.vpnConnected) {
                    androidx.compose.foundation.Canvas(Modifier.size(6.dp)) {
                        drawCircle(color = accent.fill)
                    }
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = listPathLabel(result),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_trash),
                contentDescription = "Delete speed test result",
                tint = secondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ComparisonRow(
    label: String,
    delta: Double,
    unit: String,
    higherIsBetter: Boolean,
) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val sign = if (delta > 0) "+" else ""
    val meaning = when {
        kotlin.math.abs(delta) < 0.05 -> "unchanged"
        (delta > 0) == higherIsBetter -> "better"
        label == "Jitter" -> "more variable"
        else -> "worse"
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = secondary,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = "$sign${String.format(Locale.ROOT, "%.1f", delta)} $unit · $meaning",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun listPathLabel(result: SpeedTestResult): String = when {
    result.vpnConnected && result.networkPath == NetworkPath.VPN ->
        "Via VPN" + (result.vpnServerLocation?.let { " · $it" } ?: "")
    result.vpnConnected && result.networkPath == NetworkPath.SPLIT_BYPASS -> "Direct · split tunnel bypass"
    result.vpnConnected && result.networkPath == NetworkPath.UNVERIFIED -> "VPN on · path unverified"
    result.vpnConnected -> "Direct · VPN on"
    else -> "Direct connection"
}

private fun detailPathLabel(result: SpeedTestResult): String = when (result.networkPath) {
    NetworkPath.VPN -> "VPN tunnel (verified by exit IP difference)"
    NetworkPath.SPLIT_BYPASS -> "Direct path (split tunnelling bypasses app)"
    NetworkPath.DIRECT -> if (result.vpnConnected) "Direct path while VPN was connected" else "Direct connection"
    NetworkPath.UNVERIFIED -> "VPN connected, path unverified"
}

private fun formatTimestamp(epochMs: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs))
