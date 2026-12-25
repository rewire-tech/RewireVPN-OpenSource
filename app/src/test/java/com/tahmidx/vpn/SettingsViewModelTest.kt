package com.tahmidx.vpn

import com.tahmidx.vpn.ui.settings.SettingsViewModel
import com.tahmidx.vpn.ui.theme.TahmidxVisualPreferences
import com.tahmidx.vpn.ui.theme.ThemeMode
import com.tahmidx.vpn.ui.theme.VisualPreferencesStore
import com.tahmidx.vpn.ui.theme.resolveThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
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
    fun `fresh installs follow the system theme with full motion`() = runTest {
        val viewModel = SettingsViewModel(FakeStore())
        val job = launch { viewModel.state.collect { } }
        advanceUntilIdle()

        assertEquals(ThemeMode.SYSTEM, viewModel.state.value.themeMode)
        assertFalse(viewModel.state.value.reduceMotion)
        job.cancel()
    }

    @Test
    fun `theme and motion choices are persisted`() = runTest {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store)
        val job = launch { viewModel.state.collect { } }
        advanceUntilIdle()

        viewModel.setThemeMode(ThemeMode.LIGHT)
        viewModel.setReduceMotion(true)
        advanceUntilIdle()

        assertEquals(ThemeMode.LIGHT, store.current.value.themeMode)
        assertTrue(store.current.value.reduceMotion)
        assertEquals(ThemeMode.LIGHT, viewModel.state.value.themeMode)
        job.cancel()
    }

    @Test
    fun `stored preferences are restored`() = runTest {
        val store = FakeStore(TahmidxVisualPreferences(themeMode = ThemeMode.DARK, reduceMotion = true))
        val viewModel = SettingsViewModel(store)
        val job = launch { viewModel.state.collect { } }
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, viewModel.state.value.themeMode)
        assertTrue(viewModel.state.value.reduceMotion)
        job.cancel()
    }

    @Test
    fun `upgrades without an explicit choice migrate to system`() {
        assertEquals(ThemeMode.SYSTEM, resolveThemeMode(storedMode = null, legacyDark = null))
    }

    @Test
    fun `explicit legacy choices are preserved`() {
        assertEquals(ThemeMode.DARK, resolveThemeMode(storedMode = null, legacyDark = true))
        assertEquals(ThemeMode.LIGHT, resolveThemeMode(storedMode = null, legacyDark = false))
    }

    @Test
    fun `an explicit v2 mode wins over the legacy flag`() {
        assertEquals(ThemeMode.LIGHT, resolveThemeMode(storedMode = "LIGHT", legacyDark = true))
        assertEquals(ThemeMode.SYSTEM, resolveThemeMode(storedMode = "SYSTEM", legacyDark = true))
    }

    private class FakeStore(initial: TahmidxVisualPreferences = TahmidxVisualPreferences()) : VisualPreferencesStore {
        val current = MutableStateFlow(initial)
        override val preferences: StateFlow<TahmidxVisualPreferences> = current

        override suspend fun setThemeMode(mode: ThemeMode) {
            current.value = current.value.copy(themeMode = mode)
        }

        override suspend fun setReduceMotion(enabled: Boolean) {
            current.value = current.value.copy(reduceMotion = enabled)
        }
    }
}
