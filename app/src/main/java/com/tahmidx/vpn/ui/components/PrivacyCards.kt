package com.tahmidx.vpn.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.privacy.DnsMode
import com.tahmidx.vpn.privacy.PrivacyPolicy
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.privacy.SplitMode
import com.tahmidx.vpn.vpn.VpnConnectionState

/**
 * Flat, open protection controls on Home. No glass card: compact rows with
 * quiet monochrome icons and hairline separators. Detailed explanations live
 * in Privacy & Protection and the pickers.
 */
@Composable
fun HomeProtectionControls(
    preferences: PrivacyPreferences,
    connectionState: VpnConnectionState,
    onAdBlockingChange: (Boolean) -> Unit,
    onOpenDns: () -> Unit,
    onOpenSplit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolved = PrivacyPolicy.resolveDns(preferences)
    val connected = connectionState is VpnConnectionState.Connected
    val terminating = connectionState is VpnConnectionState.Connecting ||
        connectionState is VpnConnectionState.Reconnecting ||
        connectionState is VpnConnectionState.Preparing
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxWidth()) {
        RewireSectionLabel("Protection")
        CompactControlRow(
            iconRes = R.drawable.ic_privacy_shield,
            title = "Ad blocking",
            subtitle = when {
                !preferences.adBlocking -> "Off"
                resolved.conflict -> "Unavailable with the selected DNS"
                connected && resolved.adBlockingActive -> "Active"
                terminating -> "Applying…"
                else -> "Applies when connected"
            },
            subtitleColor = if (preferences.adBlocking && resolved.conflict) {
                MaterialTheme.colorScheme.error
            } else {
                secondary
            },
            trailing = {
                RewireSwitch(
                    checked = preferences.adBlocking,
                    onCheckedChange = onAdBlockingChange,
                )
            },
        )
        RewireDivider(startInset = 0)
        val mode = preferences.effectiveSplitMode
        val count = preferences.splitPackages.size
        CompactControlRow(
            iconRes = R.drawable.ic_privacy_dns,
            title = "DNS",
            subtitle = resolved.providerLabel,
            subtitleColor = if (resolved.conflict) MaterialTheme.colorScheme.error else secondary,
            status = if (preferences.dnsMode == DnsMode.AUTO) "Automatic" else null,
            onClick = onOpenDns,
        )
        RewireDivider(startInset = 0)
        CompactControlRow(
            iconRes = R.drawable.ic_privacy_split,
            title = "Split tunnelling",
            subtitle = when (mode) {
                SplitMode.ALL -> "All apps use the VPN"
                SplitMode.EXCLUDE -> if (count == 0) "All apps use the VPN" else "$count app(s) bypass the VPN"
                SplitMode.ONLY -> if (count == 0) "Select at least one app" else "Only $count app(s) use the VPN"
            },
            subtitleColor = if (!preferences.splitPolicyValid) MaterialTheme.colorScheme.error else secondary,
            status = when (mode) {
                SplitMode.ALL -> "Off"
                SplitMode.EXCLUDE -> "Exclude"
                SplitMode.ONLY -> "Only"
            },
            onClick = onOpenSplit,
        )
    }
}

@Composable
private fun CompactControlRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    subtitleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    status: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else {
            if (status != null) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
            }
            if (onClick != null) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
