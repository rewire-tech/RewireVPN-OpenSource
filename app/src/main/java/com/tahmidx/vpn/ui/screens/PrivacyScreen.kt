package com.tahmidx.vpn.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.privacy.KillSwitchStatus
import com.tahmidx.vpn.privacy.PrivacyPolicy
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.privacy.ResolvedDns
import com.tahmidx.vpn.privacy.SplitMode
import com.tahmidx.vpn.ui.components.RewireContentMaxWidth
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.components.RewireGlassDialog
import com.tahmidx.vpn.ui.components.RewireGlassSurface
import com.tahmidx.vpn.ui.components.RewireOutlinedButton
import com.tahmidx.vpn.ui.components.RewirePageHeader
import com.tahmidx.vpn.ui.components.RewirePrimaryButton
import com.tahmidx.vpn.ui.components.RewireSectionLabel
import com.tahmidx.vpn.ui.components.RewireSettingRow
import com.tahmidx.vpn.ui.components.RewireSwitch
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import com.tahmidx.vpn.vpn.VpnConnectionState

@Composable
fun PrivacyScreen(
    preferences: PrivacyPreferences,
    connectionState: VpnConnectionState,
    killSwitch: KillSwitchStatus,
    onBack: () -> Unit,
    onAdBlockingChange: (Boolean) -> Unit,
    onUseAdGuard: () -> Unit,
    onOpenDns: () -> Unit,
    onOpenSplit: () -> Unit,
    onOpenVpnSettings: () -> Unit,
    onResume: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val connected = connectionState is VpnConnectionState.Connected
    val terminating = connectionState is VpnConnectionState.Connecting ||
        connectionState is VpnConnectionState.Reconnecting ||
        connectionState is VpnConnectionState.Preparing
    val resolved = remember(preferences) { PrivacyPolicy.resolveDns(preferences) }
    var showConflict by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onResume() }

    if (showConflict) {
        RewireGlassDialog(
            onDismissRequest = { showConflict = false },
            title = "Ad blocking needs a filtering DNS",
            confirmButton = {
                RewirePrimaryButton(
                    text = "Use AdGuard DNS",
                    onClick = {
                        showConflict = false
                        onUseAdGuard()
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    showConflict = false
                    onAdBlockingChange(true)
                }) {
                    Text("Keep my DNS", color = secondary)
                }
            },
            content = {
                Text(
                    text = "Your selected DNS server does not block ads. Use AdGuard DNS (ads & trackers) " +
                        "for ad blocking, or keep your DNS and leave ad blocking inactive.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                )
            },
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = RewireContentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TahmidxSpacing.lg)
                .padding(top = TahmidxSpacing.xs, bottom = TahmidxSpacing.xl),
        ) {
            RewirePageHeader(
                title = stringResource(R.string.privacy_title),
                subtitle = stringResource(R.string.privacy_subtitle),
                onBack = onBack,
            )

            RewireSectionLabel("Blocking")
            RewireDivider(startInset = 0)
            Column(Modifier.fillMaxWidth()) {
                RewireSettingRow(
                    iconRes = R.drawable.ic_privacy_shield,
                    title = "Ad blocking",
                    subtitle = adBlockingStatus(preferences, resolved, connected, terminating),
                    subtitleColor = when {
                        !preferences.adBlocking -> secondary
                        resolved.conflict -> MaterialTheme.colorScheme.error
                        connected && resolved.adBlockingActive -> accent.content
                        else -> secondary
                    },
                    trailing = {
                        RewireSwitch(
                            checked = preferences.adBlocking,
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    onAdBlockingChange(false)
                                } else {
                                    val next = preferences.copy(adBlocking = true)
                                    if (PrivacyPolicy.resolveDns(next).conflict) showConflict = true
                                    else onAdBlockingChange(true)
                                }
                            },
                        )
                    },
                )
                Text(
                    text = "Blocks supported advertising and tracking domains through a filtering DNS " +
                        "resolver while RewireVPN is connected. DNS filtering cannot block every ad.",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = TahmidxSpacing.sm),
                )
                RewireDivider(startInset = 0)
                RewireSettingRow(
                    iconRes = R.drawable.ic_privacy_dns,
                    title = "DNS",
                    subtitle = resolved.providerLabel,
                    subtitleColor = if (resolved.conflict) MaterialTheme.colorScheme.error else secondary,
                    onClick = onOpenDns,
                )
                RewireDivider(startInset = 0)
                RewireSettingRow(
                    iconRes = R.drawable.ic_privacy_split,
                    title = "Split tunnelling",
                    subtitle = when (preferences.effectiveSplitMode) {
                        SplitMode.ALL -> "All apps use the VPN"
                        SplitMode.EXCLUDE -> if (preferences.splitPackages.isEmpty()) {
                            "All apps use the VPN"
                        } else {
                            "${preferences.splitPackages.size} app(s) bypass the VPN"
                        }
                        SplitMode.ONLY -> if (preferences.splitPackages.isEmpty()) {
                            "Only selected · no apps chosen"
                        } else {
                            "Only ${preferences.splitPackages.size} app(s) use the VPN"
                        }
                    },
                    status = when (preferences.effectiveSplitMode) {
                        SplitMode.ALL -> "Off"
                        SplitMode.EXCLUDE -> "Exclude"
                        SplitMode.ONLY -> "Only"
                    },
                    onClick = onOpenSplit,
                )
            }

            RewireSectionLabel("System protection")
            RewireDivider(startInset = 0)
            Column(Modifier.fillMaxWidth()) {
                RewireSettingRow(
                    iconRes = R.drawable.ic_privacy_lock,
                    title = "Kill switch",
                    subtitle = killSwitchLabel(killSwitch),
                    subtitleColor = killSwitchColor(killSwitch),
                )
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = TahmidxSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.sm),
                ) {
                    Text(
                        text = when (killSwitch) {
                            KillSwitchStatus.ACTIVE ->
                                "Android lockdown is active for RewireVPN. Traffic is blocked whenever the tunnel is down."
                            KillSwitchStatus.SETUP_REQUIRED ->
                                "Always-on VPN is configured, but lockdown is off. Enable “Block connections without VPN” in Android."
                            KillSwitchStatus.OFF ->
                                "Android controls the real kill switch. Enable Always-on VPN and “Block connections without VPN” for RewireVPN in system settings."
                            KillSwitchStatus.UNAVAILABLE ->
                                "The system VPN settings could not be read while the VPN service is stopped. Connect once or open Android VPN settings to check."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                    )
                    if (killSwitch != KillSwitchStatus.UNAVAILABLE) {
                        RewireOutlinedButton(
                            text = "Open Android VPN settings",
                            onClick = onOpenVpnSettings,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (preferences.effectiveSplitMode != SplitMode.ALL) {
                        Text(
                            text = "With lockdown enabled, bypassed apps also lose internet while the VPN is down. " +
                                "Split tunnelling and system lockdown can conflict by design.",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondary,
                        )
                    }
                }
            }

            Text(
                text = "Privacy policy is applied only inside the encrypted tunnel. No browsing history, DNS logs " +
                    "or app lists are collected or uploaded.",
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
                modifier = Modifier.padding(top = TahmidxSpacing.lg, start = 4.dp, end = 4.dp),
            )
        }
    }
}

private fun adBlockingStatus(
    preferences: PrivacyPreferences,
    resolved: ResolvedDns,
    connected: Boolean,
    terminating: Boolean,
): String = when {
    !preferences.adBlocking -> "Off"
    resolved.conflict -> "Unavailable with the selected DNS"
    connected && resolved.adBlockingActive -> "Active through ${resolved.providerLabel}"
    terminating -> "Applying…"
    else -> "Applies when connected"
}

private fun killSwitchLabel(status: KillSwitchStatus): String = when (status) {
    KillSwitchStatus.ACTIVE -> "Active · Android lockdown"
    KillSwitchStatus.SETUP_REQUIRED -> "Setup required"
    KillSwitchStatus.OFF -> "Off"
    KillSwitchStatus.UNAVAILABLE -> "Unavailable while disconnected"
}

@Composable
private fun killSwitchColor(status: KillSwitchStatus): Color = when (status) {
    KillSwitchStatus.ACTIVE -> LocalRewireAccent.current.content
    KillSwitchStatus.UNAVAILABLE -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
