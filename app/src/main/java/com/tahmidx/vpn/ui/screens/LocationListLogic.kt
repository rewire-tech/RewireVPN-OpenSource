package com.tahmidx.vpn.ui.screens

import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.Country

internal object LocationListLogic {
    fun visibleCountries(
        countries: Collection<Country>,
        serversByCountry: Map<Long, List<CatalogServer>>,
        query: String,
        favoritesOnly: Boolean,
        favoriteIds: Set<Long>,
    ): List<Pair<Country, List<CatalogServer>>> {
        val needle = query.trim()
        return countries
            .sortedWith(compareBy({ it.displayOrder }, { it.name }))
            .mapNotNull { country ->
                val allServers = serversByCountry[country.id].orEmpty()
                val favoriteServers = allServers.filter { it.id in favoriteIds }
                val pool = if (favoritesOnly) favoriteServers else allServers
                if (favoritesOnly && pool.isEmpty()) return@mapNotNull null
                val countryMatches = needle.isEmpty() || country.name.contains(needle, ignoreCase = true)
                val filteredServers = when {
                    needle.isEmpty() -> pool
                    countryMatches -> pool
                    else -> pool.filter { server ->
                        server.name.contains(needle, ignoreCase = true) ||
                            server.protocol.contains(needle, ignoreCase = true)
                    }
                }
                if (!countryMatches && filteredServers.isEmpty()) return@mapNotNull null
                // When a specific server name matches, expand to show it even if
                // the country name itself did not match.
                country to filteredServers
            }
    }

    fun missingFavoriteCount(
        favoriteIds: Set<Long>,
        loadedServers: Collection<CatalogServer>,
    ): Int {
        if (favoriteIds.isEmpty()) return 0
        val loadedIds = loadedServers.mapTo(HashSet()) { it.id }
        return favoriteIds.count { it !in loadedIds }
    }
}
