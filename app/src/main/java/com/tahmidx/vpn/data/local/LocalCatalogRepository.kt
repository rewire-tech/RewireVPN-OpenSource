package com.tahmidx.vpn.data.local

import com.tahmidx.vpn.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/** Catalog backed only by encrypted, user-imported profiles. */
class LocalCatalogRepository(private val store: EncryptedProfileStore) : CatalogRepository {
    private val country = Country(1, "My profiles", "VPN", 0)

    private fun id(uuid: String): Long = UUID.fromString(uuid).mostSignificantBits
    private fun entries(): List<EncryptedProfileStore.Profile> = store.ids().mapNotNull(store::read)

    override suspend fun appConfig(): CatalogResult<AppConfig> =
        CatalogResult.Success(AppConfig("RewireVPN Open Source"))

    override suspend fun countries(page: Int): CatalogResult<Page<Country>> =
        CatalogResult.Success(Page(listOf(country), 1, 1, 1))

    override suspend fun servers(page: Int): CatalogResult<Page<CatalogServer>> = withContext(Dispatchers.IO) {
        try {
            val entries = entries()
            if (entries.map { id(it.id) }.distinct().size != entries.size) {
                return@withContext CatalogResult.Failure("Profiles have conflicting identifiers; please reimport one profile.")
            }
            val servers = entries.map { profile ->
                CatalogServer(id(profile.id), country, profile.name, "openvpn", null, 0,
                    ServerAvailability.Available, true)
            }
            CatalogResult.Success(Page(servers, 1, 1, servers.size))
        } catch (_: Exception) {
            CatalogResult.Failure("Could not read local profiles.")
        }
    }

    override suspend fun profile(serverId: Long): CatalogResult<String> = withContext(Dispatchers.IO) {
        try {
            val matches = store.ids().filter { id(it) == serverId }
            val entry = matches.singleOrNull()?.let(store::read)
            if (entry == null) CatalogResult.Failure("Profile is unavailable.") else CatalogResult.Success(entry.content)
        } catch (_: Exception) {
            CatalogResult.Failure("Could not read the selected profile.")
        }
    }

    suspend fun import(name: String, content: String): String? = withContext(Dispatchers.IO) {
        ProfileValidator.validate(content)?.let { return@withContext it }
        try {
            store.save(name, content)
            null
        } catch (_: Exception) {
            "Could not securely save the profile."
        }
    }

    suspend fun delete(serverId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            store.ids().filter { id(it) == serverId }.singleOrNull()?.let(store::delete) ?: false
        } catch (_: Exception) { false }
    }
}
