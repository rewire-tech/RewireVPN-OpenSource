package com.tahmidx.vpn.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.tahmidx.vpn.R
import com.tahmidx.vpn.privacy.DnsCatalog
import com.tahmidx.vpn.privacy.DnsMode
import com.tahmidx.vpn.privacy.DnsProvider
import com.tahmidx.vpn.privacy.DnsValidation
import com.tahmidx.vpn.privacy.InstalledApp
import com.tahmidx.vpn.privacy.InstalledApps
import com.tahmidx.vpn.privacy.PrivacyPolicy
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.privacy.SplitMode
import com.tahmidx.vpn.ui.components.EmptyState
import com.tahmidx.vpn.ui.components.RewireChip
import com.tahmidx.vpn.ui.components.RewireContentMaxWidth
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.components.RewireGlassDialog
import com.tahmidx.vpn.ui.components.RewireGlassSurface
import com.tahmidx.vpn.ui.components.RewirePageHeader
import com.tahmidx.vpn.ui.components.RewirePrimaryButton
import com.tahmidx.vpn.ui.components.RewireSearchField
import com.tahmidx.vpn.ui.components.RewireSectionLabel
import com.tahmidx.vpn.ui.components.RewireSettingRow
import com.tahmidx.vpn.ui.components.RewireSwitch
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxSpacing

private enum class DnsTab(val label: String) { BUILT_IN("Built-in"), CUSTOM("Custom") }

private enum class DnsFilter(val label: String) {
    ALL("All"),
    AD_BLOCKING("Ad blocking"),
    MALWARE("Malware"),
    FAMILY("Family"),
}

private enum class AppFilter(val label: String) { ALL("All"), SELECTED("Selected") }

@Composable
fun DnsPickerScreen(
    preferences: PrivacyPreferences,
    onBack: () -> Unit,
    onAutomatic: () -> Unit,
    onProvider: (String) -> Unit,
    onCustom: (List<String>) -> Unit,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    var query by remember { mutableStateOf("") }
    var showCustom by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(DnsTab.BUILT_IN) }
    var filter by rememberSaveable { mutableStateOf(DnsFilter.ALL) }
    val resolved = remember(preferences) { PrivacyPolicy.resolveDns(preferences) }
    val providers = remember(query, filter) {
        DnsCatalog.search(query).filter { provider ->
            when (filter) {
                DnsFilter.ALL -> true
                DnsFilter.AD_BLOCKING -> provider.blocksAds
                DnsFilter.MALWARE -> provider.blocksMalware
                DnsFilter.FAMILY -> provider.familyFilter
            }
        }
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
                .padding(horizontal = TahmidxSpacing.lg)
                .padding(top = TahmidxSpacing.xs),
        ) {
            RewirePageHeader(
                title = "DNS Server",
                subtitle = "Choose the resolver used inside the tunnel",
                onBack = onBack,
            )

            RewireSectionLabel("Active")
            RewireDivider(startInset = 0)
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (preferences.dnsMode == DnsMode.AUTO) {
                                    MaterialTheme.colorScheme.outline
                                } else {
                                    accent.fill
                                },
                            ),
                    )
                    Text(
                        text = "Active DNS",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondary,
                    )
                    Text(
                        text = when (preferences.dnsMode) {
                            DnsMode.AUTO -> "Automatic"
                            DnsMode.PROVIDER -> "Built-in"
                            DnsMode.CUSTOM -> "Custom"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = resolved.providerLabel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    text = if (resolved.servers.isEmpty()) {
                        "Server-provided resolver inside the tunnel"
                    } else {
                        resolved.servers.take(2).joinToString(" · ") +
                            if (resolved.servers.size > 2) " · +${resolved.servers.size - 2}" else ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            TabRow(
                selectedTabIndex = tab.ordinal,
                containerColor = Color.Transparent,
                contentColor = accent.content,
                modifier = Modifier.padding(top = TahmidxSpacing.sm),
            ) {
                DnsTab.entries.forEach { option ->
                    Tab(
                        selected = tab == option,
                        onClick = { tab = option },
                        text = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (tab == option) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        },
                        selectedContentColor = accent.content,
                        unselectedContentColor = secondary,
                    )
                }
            }

            if (tab == DnsTab.BUILT_IN) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = TahmidxSpacing.md),
                ) {
                    RewireSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Search providers",
                    )
                    Spacer(Modifier.height(TahmidxSpacing.sm))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
                    ) {
                        DnsFilter.entries.forEach { option ->
                            RewireChip(
                                label = option.label,
                                selected = filter == option,
                                onClick = { filter = option },
                            )
                        }
                    }
                    Spacer(Modifier.height(TahmidxSpacing.md))

                    Column(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Rewire DNS",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Official encrypted resolver (DoH) · not supported in this build, so it cannot be applied.",
                                style = MaterialTheme.typography.bodySmall,
                                color = secondary,
                            )
                        }
                        RewireDivider(startInset = 0)
                        DnsOptionRow(
                            title = "Automatic",
                            subtitle = "VPN server DNS (default)",
                            selected = preferences.dnsMode == DnsMode.AUTO,
                            iconRes = R.drawable.ic_privacy_dns,
                            onClick = onAutomatic,
                        )
                        RewireDivider(startInset = 0)
                        DnsOptionRow(
                            title = "Custom DNS",
                            subtitle = "Enter up to four IPv4 / IPv6 addresses",
                            selected = preferences.dnsMode == DnsMode.CUSTOM,
                            iconRes = R.drawable.ic_nav_settings,
                            onClick = { showCustom = true },
                        )
                        providers.forEach { provider ->
                            RewireDivider(startInset = 0)
                            val tags = buildList {
                                if (provider.blocksAds) add("Ads")
                                if (provider.blocksMalware) add("Malware")
                                if (provider.familyFilter) add("Family")
                            }
                            DnsOptionRow(
                                title = provider.provider,
                                subtitle = buildString {
                                    append(provider.profile)
                                    if (tags.isNotEmpty()) append(" · ").append(tags.joinToString(" · "))
                                },
                                selected = preferences.dnsMode == DnsMode.PROVIDER &&
                                    preferences.dnsProviderId == provider.id,
                                iconRes = providerIcon(provider),
                                onClick = { onProvider(provider.id) },
                            )
                        }
                    }

                    if (providers.isEmpty()) {
                        EmptyState(
                            title = "No providers found",
                            description = "Try a different provider name or clear the filter.",
                        )
                    }

                    Text(
                        text = "Plain DNS is used inside the encrypted VPN tunnel. Encrypted DNS (DoH/DoT) " +
                            "is not available in this build; hostnames and URLs are rejected rather than downgraded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = TahmidxSpacing.md, bottom = TahmidxSpacing.xl),
                    )
                }
            } else {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = TahmidxSpacing.md, bottom = TahmidxSpacing.xl),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(
                            text = "Custom DNS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Enter up to four IPv4 / IPv6 addresses separated by commas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        if (preferences.customDnsServers.isNotEmpty()) {
                            Text(
                                text = "Saved servers",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondary,
                                modifier = Modifier.padding(top = TahmidxSpacing.md),
                            )
                            Text(
                                text = preferences.customDnsServers.joinToString(", "),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        RewirePrimaryButton(
                            text = "Enter custom DNS",
                            onClick = { showCustom = true },
                            modifier = Modifier.fillMaxWidth().padding(top = TahmidxSpacing.md),
                        )
                    }
                    Text(
                        text = "Plain DNS is used inside the encrypted VPN tunnel. Encrypted DNS (DoH/DoT) " +
                            "is not available in this build; hostnames and URLs are rejected rather than downgraded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = TahmidxSpacing.md),
                    )
                }
            }
        }
    }

    if (showCustom) {
        var text by remember {
            mutableStateOf(preferences.customDnsServers.joinToString(", "))
        }
        var error by remember { mutableStateOf<String?>(null) }
        RewireGlassDialog(
            onDismissRequest = { showCustom = false },
            title = "Custom DNS",
            confirmButton = {
                RewirePrimaryButton(
                    text = "Apply",
                    onClick = {
                        DnsValidation.parse(text)
                            .onSuccess { showCustom = false; onCustom(it) }
                            .onFailure { error = it.message }
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showCustom = false }) {
                    Text("Cancel", color = secondary)
                }
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it; error = null },
                        label = { Text("IPv4 / IPv6 addresses") },
                        supportingText = { Text("Separate multiple servers with a comma.") },
                        isError = error != null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent.content,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = accent.content,
                        ),
                    )
                    error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
        )
    }
}

private fun providerIcon(provider: DnsProvider): Int = when {
    provider.blocksAds || provider.blocksMalware || provider.familyFilter -> R.drawable.ic_privacy_shield
    else -> R.drawable.ic_privacy_dns
}

@Composable
private fun DnsOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    iconRes: Int,
    onClick: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    RewireSettingRow(
        iconRes = iconRes,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        showChevron = false,
        trailing = {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = accent.content,
                    unselectedColor = MaterialTheme.colorScheme.outline,
                ),
            )
        },
    )
}

@Composable
fun SplitTunnelScreen(
    preferences: PrivacyPreferences,
    apps: List<InstalledApp>?,
    onBack: () -> Unit,
    onMode: (SplitMode) -> Unit,
    onTogglePackage: (String) -> Unit,
    onClear: () -> Unit,
    onLoad: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    var query by remember { mutableStateOf("") }
    var appFilter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { onLoad() }
    val searched = remember(apps, query) { apps?.let { InstalledApps.filter(it, query) } ?: emptyList() }
    val filtered = remember(searched, appFilter, preferences.splitPackages) {
        when (appFilter) {
            AppFilter.ALL -> searched
            AppFilter.SELECTED -> searched.filter { it.packageName in preferences.splitPackages }
        }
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
                .padding(horizontal = TahmidxSpacing.lg)
                .padding(top = TahmidxSpacing.xs),
        ) {
            RewirePageHeader(
                title = "Split tunnelling",
                subtitle = "Choose which apps use RewireVPN",
                onBack = onBack,
            )

            RewireSectionLabel("Routing mode")
            RewireDivider(startInset = 0)
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
                ) {
                    RewireChip(
                        label = "All apps",
                        selected = preferences.splitMode == SplitMode.ALL,
                        onClick = { onMode(SplitMode.ALL) },
                        modifier = Modifier.weight(1f),
                    )
                    RewireChip(
                        label = "Exclude",
                        selected = preferences.splitMode == SplitMode.EXCLUDE,
                        onClick = { onMode(SplitMode.EXCLUDE) },
                        modifier = Modifier.weight(1f),
                    )
                    RewireChip(
                        label = "Only",
                        selected = preferences.splitMode == SplitMode.ONLY,
                        onClick = { onMode(SplitMode.ONLY) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = when (preferences.splitMode) {
                        SplitMode.ALL -> "Every eligible app is routed through RewireVPN."
                        SplitMode.EXCLUDE -> "Selected apps bypass the VPN."
                        SplitMode.ONLY -> "Only selected apps use the VPN."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    modifier = Modifier.padding(top = TahmidxSpacing.xs, start = 0.dp, end = 0.dp),
                )
            }

            if (preferences.splitMode != SplitMode.ALL) {
                Spacer(Modifier.height(TahmidxSpacing.md))
                RewireSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search applications",
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = TahmidxSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
                ) {
                    RewireChip(
                        label = "All",
                        selected = appFilter == AppFilter.ALL,
                        onClick = { appFilter = AppFilter.ALL },
                    )
                    RewireChip(
                        label = "Selected (${preferences.splitPackages.size})",
                        selected = appFilter == AppFilter.SELECTED,
                        onClick = { appFilter = AppFilter.SELECTED },
                    )
                    Spacer(Modifier.weight(1f))
                    if (preferences.splitPackages.isNotEmpty()) {
                        TextButton(onClick = onClear) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelLarge,
                                color = secondary,
                            )
                        }
                    }
                }
                Text(
                    text = "Changes apply on the next connection. Reconnect if the VPN is already running.",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                if (preferences.splitMode == SplitMode.ONLY && preferences.splitPackages.isEmpty()) {
                    Text(
                        text = "Select at least one app. Only selected mode will not connect with an empty selection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(TahmidxSpacing.xs))
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        apps == null -> Box(
                            Modifier.fillMaxWidth().fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(color = accent.content, strokeWidth = 3.dp)
                                Text("Loading applications…", style = MaterialTheme.typography.bodySmall, color = secondary)
                            }
                        }

                        filtered.isEmpty() -> Box(
                            Modifier.fillMaxWidth().fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            EmptyState(
                                title = "No applications found",
                                description = if (appFilter == AppFilter.SELECTED) {
                                    "No selected apps match this search."
                                } else {
                                    "Try a different application name."
                                },
                            )
                        }

                        else -> LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth().fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                        ) {
                            itemsIndexed(filtered, key = { _, app -> app.packageName }) { index, app ->
                                val checked = app.packageName in preferences.splitPackages
                                SplitAppRow(
                                    app = app,
                                    checked = checked,
                                    onToggle = { onTogglePackage(app.packageName) },
                                )
                                if (index != filtered.lastIndex) {
                                    RewireDivider(startInset = 0)
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(TahmidxSpacing.sm))
                Text(
                    text = "Every eligible app is routed through RewireVPN. Select Exclude or Only to manage individual applications.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SplitAppRow(
    app: InstalledApp,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = remember(app.icon) {
            runCatching { app.icon.toBitmap(72, 72).asImageBitmap() }.getOrNull()
        }
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_settings),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(TahmidxSpacing.sm))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(TahmidxSpacing.xs))
        RewireSwitch(checked = checked, onCheckedChange = null)
    }
}
