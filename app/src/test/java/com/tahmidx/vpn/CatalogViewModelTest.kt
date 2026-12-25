package com.tahmidx.vpn

import com.tahmidx.vpn.data.*
import com.tahmidx.vpn.ui.catalog.CatalogViewModel
import com.tahmidx.vpn.ui.catalog.LoadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `concurrent loads all land in the final state`() = runTest {
        val viewModel = CatalogViewModel(FakeRepository())
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue("config should be loaded, was ${state.config}", state.config is LoadState.Data)
        assertTrue("countries should be loaded, was ${state.countries}", state.countries is LoadState.Data)
        assertTrue("servers should be loaded, was ${state.servers}", state.servers is LoadState.Data)
        assertEquals(1, (state.servers as LoadState.Data).value.size)
    }

    @Test
    fun `failure in one section does not reset the others`() = runTest {
        val viewModel = CatalogViewModel(FakeRepository(failServers = true))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.config is LoadState.Data)
        assertTrue(state.countries is LoadState.Data)
        assertTrue(state.servers is LoadState.Error)
    }

    @Test
    fun `retry reloads a failed section`() = runTest {
        val repository = FakeRepository(failServers = true)
        val viewModel = CatalogViewModel(repository)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.servers is LoadState.Error)

        repository.failServers = false
        viewModel.refreshAll()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.servers is LoadState.Data)
    }

    @Test
    fun `maintenance servers are not selectable`() = runTest {
        val viewModel = CatalogViewModel(FakeRepository(maintenance = true))
        advanceUntilIdle()
        val server = (viewModel.state.value.servers as LoadState.Data).value.single()

        viewModel.selectServer(server)

        assertEquals(null, viewModel.state.value.selectedServer)
    }

    @Test
    fun `available servers are selectable and survive a refresh`() = runTest {
        val viewModel = CatalogViewModel(FakeRepository())
        advanceUntilIdle()
        val server = (viewModel.state.value.servers as LoadState.Data).value.single()

        viewModel.selectServer(server)
        assertEquals(server.id, viewModel.state.value.selectedServer?.id)

        viewModel.refreshAll()
        advanceUntilIdle()
        assertEquals(server.id, viewModel.state.value.selectedServer?.id)
    }

    @Test
    fun `restoring the last server selects it without connecting`() = runTest {
        val viewModel = CatalogViewModel(FakeRepository())
        advanceUntilIdle()

        viewModel.restoreLastServer(1L)

        assertEquals(1L, viewModel.state.value.selectedServer?.id)
        assertEquals(null, viewModel.state.value.rememberedServerMessage)
    }

    @Test
    fun `a missing last server shows an unavailable message`() = runTest {
        val viewModel = CatalogViewModel(FakeRepository())
        advanceUntilIdle()

        viewModel.restoreLastServer(99L)

        assertEquals(null, viewModel.state.value.selectedServer)
        assertTrue(viewModel.state.value.rememberedServerMessage != null)
    }

    @Test
    fun `a maintenance last server is not selected`() = runTest {
        val viewModel = CatalogViewModel(FakeRepository(maintenance = true))
        advanceUntilIdle()

        viewModel.restoreLastServer(1L)

        assertEquals(null, viewModel.state.value.selectedServer)
        assertTrue(viewModel.state.value.rememberedServerMessage != null)
    }

    private class FakeRepository(
        var failServers: Boolean = false,
        private val maintenance: Boolean = false,
    ) : CatalogRepository {
        private val country = Country(1, "Bangladesh", "BD", 1)
        private val server = CatalogServer(
            id = 1,
            country = country,
            name = "Local E2E",
            protocol = "openvpn",
            description = null,
            displayOrder = 1,
            availability = if (maintenance) ServerAvailability.Maintenance else ServerAvailability.Available,
            connectionAvailable = !maintenance,
        )

        override suspend fun appConfig(): CatalogResult<AppConfig> =
            CatalogResult.Success(AppConfig("RewireVPN Open Source"))

        override suspend fun countries(page: Int): CatalogResult<Page<Country>> =
            CatalogResult.Success(Page(listOf(country), 1, 1, 1))

        override suspend fun servers(page: Int): CatalogResult<Page<CatalogServer>> =
            if (failServers) {
                CatalogResult.Failure("offline")
            } else {
                CatalogResult.Success(Page(listOf(server), 1, 1, 1))
            }

        override suspend fun profile(serverId: Long): CatalogResult<String> =
            CatalogResult.Success("client\nremote local-e2e.test 1194")
    }
}
