package com.tahmidx.vpn.privacy

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.privacyContext by preferencesDataStore("privacy_preferences")

enum class DnsMode { AUTO, PROVIDER, CUSTOM }

enum class SplitMode { ALL, EXCLUDE, ONLY }

data class PrivacyPreferences(
    val adBlocking: Boolean = false,
    val dnsMode: DnsMode = DnsMode.AUTO,
    val dnsProviderId: String = DnsCatalog.ADGUARD.id,
    val customDnsServers: List<String> = emptyList(),
    val splitMode: SplitMode = SplitMode.ALL,
    val splitPackages: Set<String> = emptySet(),
) {
    /** Excluding nothing is equivalent to routing every app. */
    val effectiveSplitMode: SplitMode
        get() = if (splitMode == SplitMode.EXCLUDE && splitPackages.isEmpty()) SplitMode.ALL else splitMode

    /**
     * "Only selected apps" with no selection cannot be expressed to Android and
     * must not silently become "all apps". The UI blocks connecting until at
     * least one app is chosen.
     */
    val splitPolicyValid: Boolean
        get() = !(splitMode == SplitMode.ONLY && splitPackages.isEmpty())

    /** Stable value used to detect "policy changed while connected". */
    fun fingerprint(): String = listOf(
        adBlocking, dnsMode.name, dnsProviderId, customDnsServers.joinToString(","),
        splitMode.name, splitPackages.sorted().joinToString(","),
    ).joinToString("|")
}

class PrivacyPreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.privacyContext

    val preferences: Flow<PrivacyPreferences> = dataStore.data.map { stored ->
        PrivacyPreferences(
            adBlocking = stored[AD_BLOCKING] ?: false,
            dnsMode = stored[DNS_MODE]?.let { raw -> DnsMode.entries.firstOrNull { it.name == raw } } ?: DnsMode.AUTO,
            dnsProviderId = stored[DNS_PROVIDER] ?: DnsCatalog.ADGUARD.id,
            customDnsServers = stored[CUSTOM_DNS]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
            splitMode = stored[SPLIT_MODE]?.let { raw -> SplitMode.entries.firstOrNull { it.name == raw } } ?: SplitMode.ALL,
            splitPackages = stored[SPLIT_PACKAGES] ?: emptySet(),
        )
    }

    suspend fun setAdBlocking(enabled: Boolean) = dataStore.edit { it[AD_BLOCKING] = enabled }

    suspend fun setDnsProvider(id: String) = dataStore.edit {
        it[DNS_MODE] = DnsMode.PROVIDER.name
        it[DNS_PROVIDER] = id
    }

    suspend fun setAutomaticDns() = dataStore.edit { it[DNS_MODE] = DnsMode.AUTO.name }

    suspend fun setCustomDns(servers: List<String>) = dataStore.edit {
        it[DNS_MODE] = DnsMode.CUSTOM.name
        it[CUSTOM_DNS] = servers.joinToString(",")
    }

    suspend fun setSplitMode(mode: SplitMode) = dataStore.edit { it[SPLIT_MODE] = mode.name }

    suspend fun setSplitPackages(packages: Set<String>) = dataStore.edit { it[SPLIT_PACKAGES] = packages }

    private companion object {
        val AD_BLOCKING = booleanPreferencesKey("ad_blocking")
        val DNS_MODE = stringPreferencesKey("dns_mode")
        val DNS_PROVIDER = stringPreferencesKey("dns_provider")
        val CUSTOM_DNS = stringPreferencesKey("custom_dns")
        val SPLIT_MODE = stringPreferencesKey("split_mode")
        val SPLIT_PACKAGES = stringSetPreferencesKey("split_packages")
    }
}
