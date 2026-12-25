package com.tahmidx.vpn.vpn

import android.content.Context
import android.net.VpnService
import com.tahmidx.vpn.data.CatalogResult
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.DataStoreLastServerStore
import com.tahmidx.vpn.data.DataStoreServerPreferencesStore
import com.tahmidx.vpn.data.CatalogRepository
import com.tahmidx.vpn.data.local.EncryptedProfileStore
import com.tahmidx.vpn.data.local.LocalCatalogRepository
import com.tahmidx.vpn.data.ServerSelectionMode
import com.tahmidx.vpn.privacy.PrivacyPreferencesStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared connect path for Quick Settings and always-on/boot starts.
 *
 * Uses the same centralized selection policy as the Home screen:
 * - Automatic mode picks a random healthy eligible server, avoids immediate
 *   repetition when multiple exist and retries bounded alternatives when a
 *   profile fetch fails.
 * - Manual mode uses the persisted manual server id.
 *
 * The tile performs only instant, offline checks; the service re-validates the
 * consent and server availability against live data. Profile material stays a wipeable char buffer.
 */
internal object QuickConnect {
    private const val PREPARE_TIMEOUT_MILLIS = 25_000L

    suspend fun canConnectSilently(
        context: Context,
        lastServerStore: DataStoreLastServerStore = DataStoreLastServerStore(context.applicationContext),
        serverPreferences: DataStoreServerPreferencesStore = DataStoreServerPreferencesStore(context.applicationContext),
    ): Boolean {
        val lastServerId = lastServerStore.lastServerId.first()
        serverPreferences.initialize(lastServerId)
        val selection = serverPreferences.state.first()
        val selectionReady = when (selection.effectiveMode) {
            ServerSelectionMode.AUTO -> true
            ServerSelectionMode.MANUAL -> selection.manualServerId != null || lastServerId != null
        }
        return QuickConnectRules.canConnectSilently(
            consentGranted = VpnService.prepare(context) == null,
            selectionReady = selectionReady,
        )
    }

    suspend fun prepareProfile(
        context: Context,
        lastServerStore: DataStoreLastServerStore = DataStoreLastServerStore(context.applicationContext),
        serverPreferences: DataStoreServerPreferencesStore = DataStoreServerPreferencesStore(context.applicationContext),
        privacyStore: PrivacyPreferencesStore = PrivacyPreferencesStore(context.applicationContext),
        repository: CatalogRepository = LocalCatalogRepository(EncryptedProfileStore(context.applicationContext)),
    ): CharArray? {
        if (VpnService.prepare(context) != null) return null
        val lastServerId = lastServerStore.lastServerId.first()
        serverPreferences.initialize(lastServerId)
        val selection = serverPreferences.state.first()
        val privacy = privacyStore.preferences.first()
        if (!privacy.splitPolicyValid) return null
        TunnelPolicy.apply(privacy)

        return withTimeoutOrNull(PREPARE_TIMEOUT_MILLIS) {
            val servers = (repository.servers() as? CatalogResult.Success)?.value?.items
                ?: return@withTimeoutOrNull null

            when (selection.effectiveMode) {
                ServerSelectionMode.MANUAL -> {
                    val targetId = selection.manualServerId ?: lastServerId ?: return@withTimeoutOrNull null
                    val server = servers.firstOrNull { it.id == targetId && AutoServerSelector.isEligible(it) }
                        ?: return@withTimeoutOrNull null
                    prepareServer(server, repository, AutoServerFailures.health)
                }
                ServerSelectionMode.AUTO -> {
                    val excluded = mutableSetOf<Long>()
                    repeat(AutoServerSelector.MAX_PREPARATION_ATTEMPTS) {
                        val healthy = AutoServerFailures.health.healthy(servers)
                        val candidate = AutoServerSelector.select(
                            candidates = healthy,
                            lastConnectedServerId = lastServerId,
                            excludedIds = excluded,
                        ) ?: return@repeat
                        excluded += candidate.id
                        val profile = prepareServer(candidate, repository, AutoServerFailures.health)
                        if (profile != null) return@withTimeoutOrNull profile
                    }
                    null
                }
            }
        }
    }

    private suspend fun prepareServer(
        server: CatalogServer,
        repository: CatalogRepository,
        health: AutoServerHealth,
    ): CharArray? {
        val profile = (repository.profile(server.id) as? CatalogResult.Success)?.value
        if (profile == null) {
            health.markFailure(server.id)
            return null
        }
        health.markSuccess(server.id)
        VpnConnectionManager.markConnectionTarget(server.id)
        return profile.toCharArray()
    }
}
