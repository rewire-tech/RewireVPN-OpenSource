package com.tahmidx.vpn.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.BuildConfig
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.ServerSelectionMode
import com.tahmidx.vpn.data.social.SocialPlatform
import com.tahmidx.vpn.ui.components.RewireChip
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.components.RewireOutlinedButton
import com.tahmidx.vpn.ui.components.RewireScrollScreen
import com.tahmidx.vpn.ui.components.RewireSectionLabel
import com.tahmidx.vpn.ui.components.RewireSettingRow
import com.tahmidx.vpn.ui.components.RewireSwitch
import com.tahmidx.vpn.ui.components.SocialLinksRow
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import com.tahmidx.vpn.ui.theme.TahmidxVisualPreferences
import com.tahmidx.vpn.ui.theme.ThemeMode
import com.tahmidx.vpn.vpn.VpnConnectionState

/**
 * Settings — open editorial sections separated by hairlines rather than
 * stacked glass cards. Related rows remain grouped and aligned.
 */
@Composable
fun SettingsScreen(
    preferences: TahmidxVisualPreferences,
    connectionState: VpnConnectionState,
    selectedLocation: String?,
    selectionMode: ServerSelectionMode,
    appVersion: String,
    checkingForUpdates: Boolean,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onReduceMotionChanged: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenSocial: (SocialPlatform) -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenLocations: () -> Unit,
    contentPadding: PaddingValues,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant

    RewireScrollScreen(contentPadding = contentPadding) {
        Spacer(Modifier.height(TahmidxSpacing.sm))
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Connection, appearance and app information",
            style = MaterialTheme.typography.bodySmall,
            color = secondary,
        )

        RewireSectionLabel("Appearance")
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_nav_settings,
            title = "Theme",
            subtitle = when (preferences.themeMode) {
                ThemeMode.SYSTEM -> "System follows your Android appearance"
                ThemeMode.LIGHT -> "Always use the porcelain light theme"
                ThemeMode.DARK -> "Always use the carbon dark theme"
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
        ) {
            ThemeMode.entries.forEach { mode ->
                RewireChip(
                    label = when (mode) {
                        ThemeMode.SYSTEM -> "System"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> "Dark"
                    },
                    selected = preferences.themeMode == mode,
                    onClick = { onThemeModeChanged(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_pulse,
            title = "Reduce motion",
            subtitle = "Minimize non-essential transitions",
            trailing = {
                RewireSwitch(
                    checked = preferences.reduceMotion,
                    onCheckedChange = onReduceMotionChanged,
                )
            },
        )

        RewireSectionLabel("Connection")
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_privacy_shield,
            title = "Tunnel status",
            subtitle = connectionStatusLabel(connectionState),
        )
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_nav_globe,
            title = "Server selection",
            subtitle = when (selectionMode) {
                ServerSelectionMode.AUTO ->
                    "Automatic · random eligible server" +
                        (selectedLocation?.let { " · $it" } ?: "")
                ServerSelectionMode.MANUAL -> selectedLocation ?: "Manual · no server selected"
            },
            status = if (selectionMode == ServerSelectionMode.AUTO) "Automatic" else "Manual",
            statusColor = if (selectionMode == ServerSelectionMode.AUTO) accent.content else secondary,
            onClick = onOpenLocations,
        )

        RewireSectionLabel("Updates")
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_update,
            title = "Installed version",
            status = appVersion,
            statusColor = MaterialTheme.colorScheme.onSurface,
        )
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_info,
            title = "Update channel",
            status = if (checkingForUpdates) "Checking…" else "Manual",
            statusColor = secondary,
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = TahmidxSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
        ) {
            RewireOutlinedButton(
                text = if (checkingForUpdates) "Checking…" else "Check build status",
                onClick = onCheckForUpdates,
                enabled = !checkingForUpdates,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "This open-source edition does not use a remote update service. Install newer releases from your chosen distribution source.",
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }

        RewireSectionLabel("Privacy")
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_privacy_lock,
            title = "Privacy & Protection",
            subtitle = "Ad blocking, DNS, split tunnelling and kill switch",
            onClick = onOpenPrivacy,
        )
        Text(
            text = "No analytics, advertising or tracking SDKs are included. Kill switch protection is controlled by Android Always-on VPN and lockdown.",
            style = MaterialTheme.typography.bodySmall,
            color = secondary,
            modifier = Modifier.padding(vertical = 6.dp),
        )

        RewireSectionLabel("About")
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_privacy_shield,
            title = "App",
            status = stringResource(R.string.app_name),
            statusColor = MaterialTheme.colorScheme.onSurface,
        )
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_info,
            title = "Version",
            status = appVersion,
            statusColor = MaterialTheme.colorScheme.onSurface,
        )
        RewireDivider(startInset = 0)
        RewireSettingRow(
            iconRes = R.drawable.ic_info,
            title = "Build type",
            status = if (BuildConfig.DEBUG) "Debug" else "Release",
            statusColor = MaterialTheme.colorScheme.onSurface,
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = TahmidxSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.settings_about_supporting),
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
            SocialLinksRow(onOpen = onOpenSocial)
        }

        Spacer(Modifier.height(TahmidxSpacing.xl))
    }
}

private fun connectionStatusLabel(state: VpnConnectionState): String = when (state) {
    is VpnConnectionState.Idle -> "Not connected"
    is VpnConnectionState.Preparing -> "Preparing"
    is VpnConnectionState.Connecting -> "Connecting"
    is VpnConnectionState.Reconnecting -> "Reconnecting (attempt ${state.attempt})"
    is VpnConnectionState.Connected -> "Connected"
    is VpnConnectionState.Disconnecting -> "Disconnecting"
    is VpnConnectionState.Disconnected -> "Not connected"
    is VpnConnectionState.Error -> "Connection error"
}
