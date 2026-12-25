package com.tahmidx.vpn.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.Country
import com.tahmidx.vpn.data.ServerSelectionMode
import com.tahmidx.vpn.ui.catalog.LoadState
import com.tahmidx.vpn.ui.components.CountryAccordionHeader
import com.tahmidx.vpn.ui.components.EmptyState
import com.tahmidx.vpn.ui.components.ExpressiveErrorState
import com.tahmidx.vpn.ui.components.RewireDivider
import com.tahmidx.vpn.ui.components.RewireOutlinedButton
import com.tahmidx.vpn.ui.components.RewireSearchField
import com.tahmidx.vpn.ui.components.ServerCard
import com.tahmidx.vpn.ui.components.SkeletonServerCard
import com.tahmidx.vpn.ui.locations.LatencyViewModel
import com.tahmidx.vpn.ui.theme.LocalRewireAccent
import com.tahmidx.vpn.ui.theme.TahmidxMotion
import com.tahmidx.vpn.ui.theme.TahmidxSpacing

/**
 * Locations — compact, typography-driven browser.
 *
 * Open flat list without an outer card: prominent restrained Automatic row,
 * minimal search, compact All/Favorites underline filter, consistent flag
 * glyphs and hairline separators. All existing selection, favorites, latency
 * and availability behavior is preserved.
 */
@Composable
fun LocationsScreen(
    countries: LoadState<List<Country>>,
    servers: LoadState<List<CatalogServer>>,
    selectedServerId: Long?,
    connectedServerId: Long?,
    selectionMode: ServerSelectionMode,
    favoriteServerIds: Set<Long>,
    canLoadMore: Boolean,
    isLoadingMore: Boolean,
    reduceMotion: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    expandedCountryIds: LongArray,
    onToggleCountry: (Long) -> Unit,
    onSelectAutomatic: () -> Unit,
    onServerSelected: (CatalogServer) -> Unit,
    onServerConnect: (CatalogServer) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onImport: () -> Unit,
    onDeleteSelected: () -> Unit,
    profileMessage: String?,
    contentPadding: PaddingValues,
) {
    val grouped: Map<Long, List<CatalogServer>> = remember(servers) {
        (servers as? LoadState.Data)?.value.orEmpty().groupBy { it.country.id }
    }
    val loadedServers = (servers as? LoadState.Data)?.value.orEmpty()
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }

    val latencyViewModel: LatencyViewModel = viewModel()
    val latencies by latencyViewModel.latencies.collectAsStateWithLifecycle()

    LaunchedEffect(expandedCountryIds, servers) {
        if (servers is LoadState.Data) {
            val expandedServers = servers.value.filter { it.country.id in expandedCountryIds }
            if (expandedServers.isNotEmpty()) latencyViewModel.request(expandedServers)
        }
    }
    LaunchedEffect(favoritesOnly, favoriteServerIds, servers) {
        if (favoritesOnly && servers is LoadState.Data) {
            val favoriteServers = servers.value.filter { it.id in favoriteServerIds }
            if (favoriteServers.isNotEmpty()) latencyViewModel.request(favoriteServers)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val tablet = maxWidth >= 760.dp
        val horizontal = if (tablet) 32.dp else 20.dp
        val maxContent = if (tablet) 680.dp else 560.dp
        Column(
            modifier = Modifier
                .widthIn(max = maxContent)
                .fillMaxSize()
                .padding(horizontal = horizontal)
                .padding(
                    top = contentPadding.calculateTopPadding() + TahmidxSpacing.md,
                    bottom = contentPadding.calculateBottomPadding(),
                ),
        ) {
            Text(
                text = "Locations",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = locationSummary(countries, servers),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(TahmidxSpacing.sm))

            Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Import .ovpn profile") }
            if (selectedServerId != null) {
                androidx.compose.material3.TextButton(onClick = onDeleteSelected) { Text("Remove selected profile") }
            }
            if (profileMessage != null) Text(profileMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)

            AutomaticServerRow(
                selected = selectionMode == ServerSelectionMode.AUTO,
                onClick = onSelectAutomatic,
            )
            RewireDivider(startInset = 0)

            Spacer(Modifier.height(10.dp))
            RewireSearchField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = "Search countries or servers",
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                LocationFilterTab(
                    label = "All",
                    selected = !favoritesOnly,
                    onClick = { favoritesOnly = false },
                )
                LocationFilterTab(
                    label = "Favorites (${favoriteServerIds.size})",
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = true },
                )
            }
            RewireDivider(startInset = 0)

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                when (servers) {
                    LoadState.Loading -> items(6) { SkeletonServerCard() }

                    LoadState.Empty -> item {
                        EmptyState(
                            title = "No locations yet",
                            description = "Import an OpenVPN profile to get started.",
                            actionLabel = "Reload",
                            onAction = onRetry,
                        )
                    }

                    is LoadState.Error -> item {
                        ExpressiveErrorState(
                            title = "Could not load locations",
                            description = servers.message,
                            onRetry = onRetry,
                        )
                    }

                    is LoadState.Data -> {
                        val countryMap = linkedMapOf<Long, Country>()
                        (countries as? LoadState.Data)?.value?.forEach { countryMap[it.id] = it }
                        servers.value.forEach { countryMap.putIfAbsent(it.country.id, it.country) }
                        val visible = LocationListLogic.visibleCountries(
                            countries = countryMap.values,
                            serversByCountry = grouped,
                            query = query,
                            favoritesOnly = favoritesOnly,
                            favoriteIds = favoriteServerIds,
                        )

                        if (visible.isEmpty()) {
                            item {
                                if (favoritesOnly) {
                                    val hasAnyLoadedFavorite = servers.value.any { it.id in favoriteServerIds }
                                    EmptyState(
                                        title = if (hasAnyLoadedFavorite) "No favorites found" else "No favorites yet",
                                        description = when {
                                            hasAnyLoadedFavorite ->
                                                "Try a different search or clear the Favorites filter."
                                            favoriteServerIds.isNotEmpty() ->
                                                "Your saved favorites are no longer in the current catalog."
                                            else ->
                                                "Tap the star on any server to keep it here for quick access."
                                        },
                                    )
                                } else {
                                    EmptyState(
                                        title = "No locations found",
                                        description = "Try a different country or server name.",
                                    )
                                }
                            }
                        }

                        items(visible, key = { "country-${it.first.id}" }) { (country, countryServers) ->
                            val expanded = CountryListLogic.isExpanded(expandedCountryIds, country.id) ||
                                query.isNotBlank()
                            Column {
                                CountryAccordionHeader(
                                    countryName = country.name,
                                    countryCode = country.code,
                                    count = countryServers.size,
                                    expanded = expanded,
                                    reduceMotion = reduceMotion,
                                    onClick = { onToggleCountry(country.id) },
                                )
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically(
                                        animationSpec = tween(
                                            if (reduceMotion) 0 else TahmidxMotion.standard,
                                        ),
                                    ) + fadeIn(),
                                    exit = shrinkVertically(
                                        animationSpec = tween(
                                            if (reduceMotion) 0 else TahmidxMotion.quick,
                                        ),
                                    ) + fadeOut(),
                                ) {
                                    Column {
                                        RewireDivider(startInset = 38)
                                        if (countryServers.isEmpty()) {
                                            Text(
                                                text = if (favoritesOnly) {
                                                    "No favorites in this country."
                                                } else {
                                                    "No servers loaded for this country yet."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(
                                                    start = 38.dp,
                                                    end = TahmidxSpacing.md,
                                                    top = TahmidxSpacing.sm,
                                                    bottom = TahmidxSpacing.sm,
                                                ),
                                            )
                                        } else {
                                            countryServers.forEachIndexed { index, server ->
                                                ServerCard(
                                                    server = server,
                                                    selected = server.id == selectedServerId,
                                                    connected = server.id == connectedServerId,
                                                    favorite = server.id in favoriteServerIds,
                                                    latencyMs = latencies[server.id],
                                                    onClick = { onServerSelected(server) },
                                                    onToggleFavorite = { onToggleFavorite(server.id) },
                                                    onConnect = { onServerConnect(server) },
                                                )
                                                if (index != countryServers.lastIndex) {
                                                    RewireDivider(startInset = 38)
                                                }
                                            }
                                        }
                                    }
                                }
                                RewireDivider(startInset = 0)
                            }
                        }

                        if (favoritesOnly) {
                            val missing = LocationListLogic.missingFavoriteCount(favoriteServerIds, loadedServers)
                            if (missing > 0) {
                                item {
                                    Text(
                                        text = if (missing == 1) {
                                            "1 saved favorite is no longer in the catalog and cannot be connected."
                                        } else {
                                            "$missing saved favorites are no longer in the catalog and cannot be connected."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 10.dp),
                                    )
                                }
                            }
                        }

                        if (canLoadMore) {
                            item {
                                Spacer(Modifier.height(10.dp))
                                RewireOutlinedButton(
                                    text = if (isLoadingMore) "Loading…" else "Load more locations",
                                    onClick = onLoadMore,
                                    enabled = !isLoadingMore,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationFilterTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    Column(
        modifier = Modifier
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(5.dp))
        Canvas(Modifier.width(22.dp).height(2.dp)) {
            if (selected) drawRect(color = accent.fill)
            else drawRect(color = Color.Transparent)
        }
    }
}

@Composable
private fun AutomaticServerRow(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalRewireAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    color = if (selected) accent.content else MaterialTheme.colorScheme.outline,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Canvas(Modifier.size(8.dp)) { drawCircle(color = accent.fill) }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "Automatic",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "Random eligible server for each new connection",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Automatic selected",
                tint = accent.content,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun locationSummary(
    countries: LoadState<List<Country>>,
    servers: LoadState<List<CatalogServer>>,
): String = when {
    servers is LoadState.Data && countries is LoadState.Data -> {
        val countryCount = countries.value.size
        val serverCount = servers.value.size
        "$countryCount ${if (countryCount == 1) "country" else "countries"} · " +
            "$serverCount ${if (serverCount == 1) "server" else "servers"}"
    }
    countries is LoadState.Data -> "${countries.value.size} countries available"
    countries is LoadState.Loading || servers is LoadState.Loading -> "Loading locations…"
    countries is LoadState.Empty -> "No countries returned"
    countries is LoadState.Error -> "Country details are temporarily unavailable"
    else -> "VPN locations"
}
