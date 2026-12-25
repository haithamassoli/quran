package com.haithamassoli.aywabayan.ui.settings

import app.cash.turbine.test
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.app.AppViewModel
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SettingsViewModelTest : MainDispatcherTest() {
    @Test
    fun showsTheStoredTheme() =
        runTest {
            val viewModel = SettingsViewModel(FakeSettingsRepository(ThemeMode.DARK), logger)

            viewModel.themeMode.test {
                assertEquals(ThemeMode.DARK, expectMostRecentItem())
            }
        }

    @Test
    fun pickingAThemeStoresItAndUpdatesTheState() =
        runTest {
            val repository = FakeSettingsRepository()
            val viewModel = SettingsViewModel(repository, logger)

            viewModel.themeMode.test {
                assertEquals(ThemeMode.SYSTEM, expectMostRecentItem())

                viewModel.setThemeMode(ThemeMode.DARK)
                assertEquals(ThemeMode.DARK, awaitItem())
                assertEquals(ThemeMode.DARK, repository.stored)

                viewModel.setThemeMode(ThemeMode.LIGHT)
                assertEquals(ThemeMode.LIGHT, awaitItem())
                assertEquals(ThemeMode.LIGHT, repository.stored)
            }
        }

    @Test
    fun theAppFollowsAThemePickedInSettings() =
        runTest {
            val repository = FakeSettingsRepository(ThemeMode.LIGHT)
            val appViewModel = AppViewModel(repository, FakeDataPack())
            val settingsViewModel = SettingsViewModel(repository, logger)

            assertEquals(ThemeMode.LIGHT, appViewModel.themeMode.value)

            settingsViewModel.setThemeMode(ThemeMode.DARK)

            assertEquals(ThemeMode.DARK, appViewModel.themeMode.value)
        }

    @Test
    fun showsTheStoredToggles() =
        runTest {
            val repository = FakeSettingsRepository()
            repository.blackBackgroundState.value = true
            repository.topicSectionsState.value = true
            val viewModel = SettingsViewModel(repository, logger)

            viewModel.blackBackground.test { assertTrue(expectMostRecentItem()) }
            viewModel.topicSections.test { assertTrue(expectMostRecentItem()) }
        }

    // One case per opt-in switch: a setter wired to another setting fails its own row.
    @Test
    fun eachOptInSwitchStartsOffAndStoresBothWays() =
        runTest {
            for (switch in optInSwitches) {
                val repository = FakeSettingsRepository()
                val viewModel = SettingsViewModel(repository, logger)

                switch.state(viewModel).test(name = switch.name) {
                    assertFalse(expectMostRecentItem(), switch.name)

                    switch.set(viewModel, true)
                    assertTrue(awaitItem(), switch.name)
                    assertTrue(switch.stored(repository), switch.name)

                    switch.set(viewModel, false)
                    assertFalse(awaitItem(), switch.name)
                    assertFalse(switch.stored(repository), switch.name)
                }
            }
        }

    @Test
    fun theAppFollowsTheBlackBackgroundPickedInSettings() =
        runTest {
            val repository = FakeSettingsRepository()
            val appViewModel = AppViewModel(repository, FakeDataPack())
            val settingsViewModel = SettingsViewModel(repository, logger)

            assertFalse(appViewModel.blackBackground.value)

            settingsViewModel.setBlackBackground(true)

            assertTrue(appViewModel.blackBackground.value)
        }

    /** A switch of the settings screen: what it shows, how it is set and what the repository then holds. */
    private class Switch(
        val name: String,
        val state: (SettingsViewModel) -> StateFlow<Boolean>,
        val set: (SettingsViewModel, Boolean) -> Unit,
        val stored: (FakeSettingsRepository) -> Boolean,
    )

    private val optInSwitches =
        listOf(
            Switch("black background", { it.blackBackground }, { vm, on -> vm.setBlackBackground(on) }) {
                it.blackBackgroundState.value
            },
            Switch("white background", { it.whiteBackground }, { vm, on -> vm.setWhiteBackground(on) }) {
                it.whiteBackground.value
            },
            Switch("cream background", { it.creamBackground }, { vm, on -> vm.setCreamBackground(on) }) {
                it.creamBackground.value
            },
            Switch("topic sections", { it.topicSections }, { vm, on -> vm.setTopicSections(on) }) {
                it.topicSectionsState.value
            },
            Switch("similar passages", { it.similarMarks }, { vm, on -> vm.setSimilarMarks(on) }) {
                it.similarMarks.value
            },
            Switch("vertical scroll", { it.verticalScroll }, { vm, on -> vm.setVerticalScroll(on) }) {
                it.verticalScroll.value
            },
            Switch("compact spread", { it.compactSpread }, { vm, on -> vm.setCompactSpread(on) }) {
                it.compactSpread.value
            },
        )
}
