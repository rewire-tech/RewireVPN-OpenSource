package com.tahmidx.vpn.data

/** Local application metadata (no private backend). */
data class AppConfig(val appName: String)

data class Country(val id: Long, val name: String, val code: String, val displayOrder: Int)
enum class ServerAvailability { Available, Maintenance }

/** A locally imported OpenVPN profile exposed through the catalog UI model. */
data class CatalogServer(
    val id: Long,
    val country: Country,
    val name: String,
    val protocol: String,
    val description: String?,
    val displayOrder: Int,
    val availability: ServerAvailability,
    val connectionAvailable: Boolean,
    val hostnameOrIp: String = "",
    val port: Int = 0,
)

data class Page<T>(val items: List<T>, val currentPage: Int, val lastPage: Int, val total: Int)
sealed interface CatalogResult<out T> {
    data class Success<T>(val value: T) : CatalogResult<T>
    data class Failure(val message: String) : CatalogResult<Nothing>
}

interface CatalogRepository {
    suspend fun appConfig(): CatalogResult<AppConfig>
    suspend fun countries(page: Int = 1): CatalogResult<Page<Country>>
    suspend fun servers(page: Int = 1): CatalogResult<Page<CatalogServer>>
    suspend fun profile(serverId: Long): CatalogResult<String>
}
