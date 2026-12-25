package com.tahmidx.vpn.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.stats.VpnStatsUiState
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxSpacing
import com.tahmidx.vpn.vpn.VpnConnectionState

private enum class InsightsTab(val label: String) {
    SPEED_TEST("Speed Test"),
    DATA_USAGE("Data Usage"),
    HISTORY("History"),
}

/**
 * Insights destination: instrument-grade Speed Test, editorial Data Usage and
 * local Speed Test History. Navigation uses quiet underlined labels instead of
 * heavy filled segments.
 */
@Composable
fun InsightsScreen(
    reduceMotion: Boolean,
    connectionState: VpnConnectionState,
    activeServer: CatalogServer?,
    stats: VpnStatsUiState,
    catalogServers: List<CatalogServer>,
    contentPadding: PaddingValues,
) {
    var tabName by rememberSaveable { mutableStateOf(InsightsTab.SPEED_TEST.name) }
    val tab = InsightsTab.entries.firstOrNull { it.name == tabName } ?: InsightsTab.SPEED_TEST

    val speedViewModel: SpeedTestViewModel = viewModel()
    val speedState by speedViewModel.state.collectAsStateWithLifecycle()
    val history by speedViewModel.history.collectAsStateWithLifecycle()
    val usageViewModel: UsageViewModel = viewModel()
    val ledger by usageViewModel.ledger.collectAsStateWithLifecycle()

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val tablet = maxWidth >= 760.dp
        val horizontal = if (tablet) 32.dp else 20.dp
        val maxContent = if (tablet) 920.dp else 560.dp
        Column(
            modifier = Modifier
                .widthIn(max = maxContent)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = horizontal),
        ) {
            Spacer(Modifier.height(TahmidxSpacing.md))
            Text(
                text = "Insights",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(TahmidxSpacing.sm))
            InsightsUnderlineTabs(
                selected = tab,
                onSelect = { tabName = it.name },
            )
            Spacer(Modifier.height(if (tablet) 16.dp else 12.dp))

            when (tab) {
                InsightsTab.SPEED_TEST -> SpeedTestPanel(
                    state = speedState,
                    reduceMotion = reduceMotion,
                    connectionState = connectionState,
                    activeServer = activeServer,
                    onStart = { vpnConnected, serverId, location ->
                        speedViewModel.requestStart(vpnConnected, serverId, location)
                    },
                    onConfirmMobileData = speedViewModel::confirmMobileData,
                    onDismissMobileData = speedViewModel::dismissMobileDataWarning,
                    onCancel = speedViewModel::cancelTest,
                )

                InsightsTab.DATA_USAGE -> UsagePanel(
                    ledger = ledger,
                    stats = stats,
                    connectionState = connectionState,
                    catalogServers = catalogServers,
                    onResetHistory = usageViewModel::resetHistory,
                    reduceMotion = reduceMotion,
                )

                InsightsTab.HISTORY -> HistoryPanel(
                    history = history,
                    onDelete = speedViewModel::deleteResult,
                    onClear = speedViewModel::clearHistory,
                )
            }

            Spacer(Modifier.height(TahmidxSpacing.xl))
        }
    }
}

@Composable
private fun InsightsUnderlineTabs(
    selected: InsightsTab,
    onSelect: (InsightsTab) -> Unit,
) {
    val accent = LocalRewireAccent.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InsightsTab.entries.forEach { item ->
                val active = item == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clickable(role = Role.Tab, onClick = { onSelect(item) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .height(2.dp)
                                .fillMaxWidth(0.34f)
                                .background(if (active) accent.fill else Color.Transparent),
                        )
                    }
                }
            }
        }
        RewireDivider(startInset = 0)
    }
}
