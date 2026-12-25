package com.tahmidx.vpn.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.data.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data object Empty : LoadState<Nothing>
    data class Data<T>(val value: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

data class CatalogUiState(
    val config: LoadState<AppConfig> = LoadState.Loading,
    val countries: LoadState<List<Country>> = LoadState.Loading,
    val servers: LoadState<List<CatalogServer>> = LoadState.Loading,
    val nextServerPage: Int? = null,
    val isLoadingMore: Boolean = false,
    val selectedServer: CatalogServer? = null,
    val rememberedServerMessage: String? = null,
    val selectionMode: ServerSelectionMode = ServerSelectionMode.AUTO,
    val manualServerId: Long? = null,
    val favoriteServerIds: Set<Long> = emptySet(),
)

/**
 * Catalog and server-selection state holder.
 *
 * Config, countries and servers load concurrently, so every state change is an
 * atomic [MutableStateFlow.update]. Selection mode and favorites are persisted
 * locally by [ServerPreferencesStore]; Automatic mode is the default for new
 * installs and Manual mode preserves an existing chosen server on upgrade.
 */
class CatalogViewModel(
    private val repository: CatalogRepository,
    private val serverPreferences: ServerPreferencesStore = InMemoryServerPreferencesStore(),
) : ViewModel() {
    private val mutableState = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = mutableState.asStateFlow()

    private var lastRestoreId: Long? = null
    private var lastRestoreServerCount: Int = -1

    init {
        viewModelScope.launch {
            serverPreferences.state.collect { prefs -> applyPreferences(prefs) }
        }
        refresh()
    }

    fun refresh() {
        val selected = mutableState.value.selectedServer
        lastRestoreId = null
        lastRestoreServerCount = -1
        mutableState.value = CatalogUiState(
            selectedServer = selected,
            selectionMode = mutableState.value.selectionMode,
            manualServerId = mutableState.value.manualServerId,
            favoriteServerIds = mutableState.value.favoriteServerIds,
        )
        viewModelScope.launch { loadConfig() }
        viewModelScope.launch { loadCountries() }
        viewModelScope.launch { loadServers(1, replace = true) }
    }

    fun retryServers() = refresh()

    /** Reloads config, countries and the first server page. */
    fun refreshAll() = refresh()

    fun loadMoreServers() {
        val page = mutableState.value.nextServerPage ?: return
        if (mutableState.value.isLoadingMore) return
        viewModelScope.launch { loadServers(page, replace = false) }
    }

    /**
     * Explicit manual selection. Any available server can be chosen; tapping it
     * also switches the persisted selection mode to Manual.
     */
    fun selectServer(server: CatalogServer) {
        if (!server.connectionAvailable) return
        mutableState.update {
            it.copy(
                selectedServer = server,
                rememberedServerMessage = null,
                selectionMode = ServerSelectionMode.MANUAL,
                manualServerId = server.id,
            )
        }
        viewModelScope.launch { serverPreferences.setManual(server.id) }
    }

    /** Restores Automatic mode and clears any fixed display target. */
    fun selectAutomatic() {
        mutableState.update {
            it.copy(
                selectionMode = ServerSelectionMode.AUTO,
                manualServerId = null,
                selectedServer = null,
                rememberedServerMessage = null,
            )
        }
        viewModelScope.launch { serverPreferences.setAutomatic() }
    }

    /**
     * Shows the actual server chosen for an Automatic connection while the
     * attempt/connection is active. Does not change the persisted mode.
     */
    fun displayAutomaticTarget(server: CatalogServer?) {
        if (mutableState.value.selectionMode != ServerSelectionMode.AUTO) return
        mutableState.update { it.copy(selectedServer = server) }
    }

    fun clearAutomaticDisplay() {
        if (mutableState.value.selectionMode != ServerSelectionMode.AUTO) return
        mutableState.update { if (it.selectedServer != null) it.copy(selectedServer = null) else it }
    }

    fun toggleFavorite(serverId: Long) {
        val current = mutableState.value.favoriteServerIds
        val favorite = serverId !in current
        val next = if (favorite) current + serverId else current - serverId
        mutableState.update { it.copy(favoriteServerIds = next) }
        viewModelScope.launch { serverPreferences.setFavorite(serverId, favorite) }
    }

    /** Runs the one-time Automatic/Manual upgrade migration. */
    fun initializeSelection(lastConnectedServerId: Long?) {
        viewModelScope.launch {
            serverPreferences.initialize(lastConnectedServerId)
            applyPreferences(serverPreferences.state.first())
        }
    }

    /**
     * Restores the last successfully connected manual server after a cold start.
     * Never connects automatically. Automatic mode does not pin a fixed server.
     */
    fun restoreLastServer(serverId: Long?) {
        if (serverId == null || mutableState.value.selectedServer != null) return
        val loaded = (mutableState.value.servers as? LoadState.Data)?.value ?: return
        if (lastRestoreId == serverId && lastRestoreServerCount == loaded.size) return
        lastRestoreId = serverId
        lastRestoreServerCount = loaded.size

        val server = loaded.firstOrNull { it.id == serverId }
        mutableState.update { state ->
            when {
                server == null -> state.copy(
                    rememberedServerMessage = "Your last server is no longer available. Choose another location.",
                )
                !server.connectionAvailable -> state.copy(
                    rememberedServerMessage = "Your last server is unavailable. Choose another location.",
                )
                else -> state.copy(
                    selectedServer = server,
                    rememberedServerMessage = null,
                )
            }
        }
    }

    private fun applyPreferences(prefs: ServerPreferencesState) {
        mutableState.update { state ->
            val loaded = (state.servers as? LoadState.Data)?.value.orEmpty()
            val mode = prefs.effectiveMode
            val manual = prefs.manualServerId?.let { id -> loaded.firstOrNull { it.id == id } }
            var selected = state.selectedServer
            if (mode == ServerSelectionMode.AUTO && state.selectionMode != ServerSelectionMode.AUTO) {
                selected = null
            } else if (mode == ServerSelectionMode.MANUAL &&
                state.manualServerId != prefs.manualServerId &&
                manual != null
            ) {
                selected = manual
            }
            state.copy(
                selectionMode = mode,
                manualServerId = prefs.manualServerId,
                favoriteServerIds = prefs.favoriteServerIds,
                selectedServer = selected,
                rememberedServerMessage = if (mode == ServerSelectionMode.AUTO) null else state.rememberedServerMessage,
            )
        }
    }

    private suspend fun loadConfig() {
        val result = repository.appConfig().asLoadState()
        mutableState.update { it.copy(config = result) }
    }

    private suspend fun loadCountries() {
        val result = repository.countries().asPageLoadState { it.items }
        mutableState.update { it.copy(countries = result) }
    }

    private suspend fun loadServers(page: Int, replace: Boolean) {
        mutableState.update { state ->
            state.copy(
                isLoadingMore = !replace,
                servers = if (replace) LoadState.Loading else state.servers,
            )
        }
        val existing = (mutableState.value.servers as? LoadState.Data)?.value.orEmpty()
        when (val result = repository.servers(page)) {
            is CatalogResult.Failure -> {
                mutableState.update { state ->
                    state.copy(
                        servers = if (replace) LoadState.Error(result.message) else LoadState.Data(existing),
                        isLoadingMore = false,
                    )
                }
            }
            is CatalogResult.Success -> {
                val items = if (replace) result.value.items else existing + result.value.items
                mutableState.update { state ->
                    val selected = state.selectedServer?.let { selected -> items.firstOrNull { it.id == selected.id } }
                        ?: state.manualServerId?.let { id -> items.firstOrNull { it.id == id } }
                            ?.takeIf { state.selectionMode == ServerSelectionMode.MANUAL }
                    state.copy(
                        servers = if (items.isEmpty()) LoadState.Empty else LoadState.Data(items),
                        nextServerPage = if (result.value.currentPage < result.value.lastPage) result.value.currentPage + 1 else null,
                        isLoadingMore = false,
                        selectedServer = selected,
                    )
                }
            }
        }
    }

    private fun <T> CatalogResult<T>.asLoadState(): LoadState<T> = when (this) {
        is CatalogResult.Success -> LoadState.Data(value)
        is CatalogResult.Failure -> LoadState.Error(message)
    }

    private fun <T, R> CatalogResult<Page<T>>.asPageLoadState(map: (Page<T>) -> R): LoadState<R> = when (this) {
        is CatalogResult.Success -> if (value.items.isEmpty()) LoadState.Empty else LoadState.Data(map(value))
        is CatalogResult.Failure -> LoadState.Error(message)
    }

    companion object {
        fun factory(repository: CatalogRepository, serverPreferences: ServerPreferencesStore? = null) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    if (serverPreferences != null) CatalogViewModel(repository, serverPreferences) as T
                    else CatalogViewModel(repository) as T
            }
    }
}
