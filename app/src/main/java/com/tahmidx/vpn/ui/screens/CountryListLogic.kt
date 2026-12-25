package com.tahmidx.vpn.ui.screens

import com.tahmidx.vpn.data.Country

/** Pure country-list helpers, kept testable outside Compose. */
internal object CountryListLogic {
    fun filter(countries: Collection<Country>, query: String): List<Country> {
        val needle = query.trim()
        return countries.filter { country ->
            needle.isEmpty() || country.name.contains(needle, ignoreCase = true)
        }
    }

    fun toggle(expanded: LongArray, countryId: Long): LongArray =
        if (countryId in expanded) {
            expanded.filterNot { it == countryId }.toLongArray()
        } else {
            expanded + longArrayOf(countryId)
        }

    fun isExpanded(expanded: LongArray, countryId: Long): Boolean = countryId in expanded
}
