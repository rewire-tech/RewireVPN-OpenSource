package com.tahmidx.vpn

import com.tahmidx.vpn.data.AppConfig
import com.tahmidx.vpn.data.CatalogRepository
import com.tahmidx.vpn.data.CatalogResult
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.Country
import com.tahmidx.vpn.data.Page
import com.tahmidx.vpn.data.ServerAvailability
import com.tahmidx.vpn.ui.catalog.CatalogViewModel
import com.tahmidx.vpn.ui.profile.ProfilePreparationState
import com.tahmidx.vpn.ui.profile.ProfilePreparationViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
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

class ProfilePreparationViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setMainDispatcher() = Dispatchers.setMain(dispatcher)
    @After fun resetMainDispatcher() = Dispatchers.resetMain()

    @Test fun profile_is_not_prefetched_when_the_view_model_is_created() {
        val repository = FakeRepository()
        ProfilePreparationViewModel(repository)
        assertEquals(0, repository.profileRequests)
    }

    @Test fun catalog_loading_never_prefetches_a_profile() = runTest {
        val repository = FakeRepository()
        CatalogViewModel(repository)

        advanceUntilIdle()
        assertEquals(0, repository.profileRequests)
    }

    @Test fun unavailable_profile_blocks_profile_retrieval() {
        val repository = FakeRepository()
        val viewModel = ProfilePreparationViewModel(repository)

        viewModel.prepare(availableServer(available = false))

        assertEquals(0, repository.profileRequests)
        assertTrue(viewModel.state.value is ProfilePreparationState.Error)
    }

    @Test fun explicit_prepare_requests_once_and_duplicate_taps_are_ignored() = runTest {
        val pending = CompletableDeferred<CatalogResult<String>>()
        val repository = FakeRepository(profileResult = pending)
        val viewModel = ProfilePreparationViewModel(repository)

        viewModel.prepare(availableServer())
        viewModel.prepare(availableServer())
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repository.profileRequests)
        assertTrue(viewModel.state.value is ProfilePreparationState.Loading)

        pending.complete(CatalogResult.Success("client\nremote vpn.example.test 1194"))
        advanceUntilIdle()
        assertTrue(viewModel.state.value is ProfilePreparationState.Ready)
    }

    @Test fun failed_request_can_be_retried_without_persisting_a_profile() = runTest {
        val repository = FakeRepository(profileResults = ArrayDeque(listOf(
            CatalogResult.Failure("The profile is temporarily unavailable."),
            CatalogResult.Success("profile"),
        )))
        val viewModel = ProfilePreparationViewModel(repository)

        viewModel.prepare(availableServer())
        advanceUntilIdle()
        assertTrue(viewModel.state.value is ProfilePreparationState.Error)

        viewModel.prepare(availableServer())
        advanceUntilIdle()
        assertEquals(2, repository.profileRequests)
        assertTrue(viewModel.state.value is ProfilePreparationState.Ready)
    }

    @Test fun prepared_plaintext_is_cleared_when_the_selected_server_changes() = runTest {
        val repository = FakeRepository(profileResults = ArrayDeque(listOf(CatalogResult.Success("profile"))))
        val viewModel = ProfilePreparationViewModel(repository)

        viewModel.prepare(availableServer())
        advanceUntilIdle()
        viewModel.onSelectedServerChanged(8)

        assertTrue(viewModel.state.value is ProfilePreparationState.Idle)
        assertEquals(null, viewModel.consumePreparedProfile(7))
    }

    private fun availableServer(available: Boolean = true) = CatalogServer(
        id = 7,
        country = Country(1, "My profiles", "VPN", 0),
        name = "Imported profile",
        protocol = "openvpn",
        description = null,
        displayOrder = 1,
        availability = if (available) ServerAvailability.Available else ServerAvailability.Maintenance,
        connectionAvailable = available,
    )

    private class FakeRepository(
        private val profileResult: CompletableDeferred<CatalogResult<String>>? = null,
        private val profileResults: ArrayDeque<CatalogResult<String>> = ArrayDeque(),
    ) : CatalogRepository {
        var profileRequests = 0
        override suspend fun appConfig() = CatalogResult.Success(AppConfig("RewireVPN Open Source"))
        override suspend fun countries(page: Int) = CatalogResult.Success(Page(emptyList<Country>(), 1, 1, 0))
        override suspend fun servers(page: Int) = CatalogResult.Success(Page(emptyList<CatalogServer>(), 1, 1, 0))
        override suspend fun profile(serverId: Long): CatalogResult<String> {
            profileRequests++
            return profileResult?.await() ?: profileResults.removeFirstOrNull() ?: CatalogResult.Success("profile")
        }
    }
}
