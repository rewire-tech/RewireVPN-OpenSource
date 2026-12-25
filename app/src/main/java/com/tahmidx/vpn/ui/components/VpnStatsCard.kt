package com.tahmidx.vpn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.data.MetricFormat
import com.tahmidx.vpn.ui.stats.VpnStatsUiState
import com.tahmidx.vpn.ui.theme.TahmidxSpacing

/** Minimal neutral live-session stats card (Home renders its own inline variant). */
@Composable
fun VpnStatsCard(
    stats: VpnStatsUiState,
    connected: Boolean,
    modifier: Modifier = Modifier,
) {
    RewireCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(TahmidxSpacing.md),
    ) {
        Text(
            text = if (connected) "Live session" else "Session",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!connected) {
            Spacer(Modifier.height(TahmidxSpacing.xs))
            Text(
                text = "Connection statistics appear while the VPN is connected.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@RewireCard
        }
        Spacer(Modifier.height(TahmidxSpacing.sm))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.md)) {
            StatsValue("Download", MetricFormat.bytesPerSecond(stats.downloadBytesPerSecond), Modifier.weight(1f))
            StatsValue("Upload", MetricFormat.bytesPerSecond(stats.uploadBytesPerSecond), Modifier.weight(1f))
        }
        Spacer(Modifier.height(TahmidxSpacing.sm))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.md)) {
            StatsValue("Ping", MetricFormat.milliseconds(stats.pingMs), Modifier.weight(1f))
            StatsValue("Duration", MetricFormat.duration(stats.sessionSeconds), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatsValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
