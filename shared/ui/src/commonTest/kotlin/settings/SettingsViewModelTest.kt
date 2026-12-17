package com.haithamassoli.aywabayan.ui.settings

import app.cash.turbine.test
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.app.AppViewModel
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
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

    @Test
    fun blackBackgroundAndTopicSectionsAreOffByDefault() =
        runTest {
            val viewModel = SettingsViewModel(FakeSettingsRepository(), logger)

            viewModel.blackBackground.test { assertFalse(expectMostRecentItem()) }
            viewModel.topicSections.test { assertFalse(expectMostRecentItem()) }
        }

    @Test
    fun togglingTheBlackBackgroundStoresIt() =
        runTest {
            val repository = FakeSettingsRepository()
            val viewModel = SettingsViewModel(repository, logger)

            viewModel.blackBackground.test {
                assertFalse(expectMostRecentItem())

                viewModel.setBlackBackground(true)
                assertTrue(awaitItem())
                assertTrue(repository.blackBackgroundState.value)

                viewModel.setBlackBackground(false)
                assertFalse(awaitItem())
                assertFalse(repository.blackBackgroundState.value)
            }
        }

    @Test
    fun verticalScrollIsOptInAndCanBeTurnedOff() =
        runTest {
            val repository = FakeSettingsRepository()
            val viewModel = SettingsViewModel(repository, logger)
            viewModel.verticalScroll.test {
                assertFalse(expectMostRecentItem())
                viewModel.setVerticalScroll(true)
                assertTrue(awaitItem())
                assertTrue(repository.verticalScroll.value)
                viewModel.setVerticalScroll(false)
                assertFalse(awaitItem())
            }
        }

    @Test
    fun compactSpreadIsOptInAndCanBeTurnedOff() =
        runTest {
            val repository = FakeSettingsRepository()
            val viewModel = SettingsViewModel(repository, logger)
            viewModel.compactSpread.test {
                assertFalse(expectMostRecentItem())
                viewModel.setCompactSpread(true)
                assertTrue(awaitItem())
                assertTrue(repository.compactSpread.value)
                viewModel.setCompactSpread(false)
                assertFalse(awaitItem())
            }
        }

    @Test
    fun togglingTopicSectionsStoresIt() =
        runTest {
            val repository = FakeSettingsRepository()
            val viewModel = SettingsViewModel(repository, logger)

            viewModel.topicSections.test {
                assertFalse(expectMostRecentItem())

                viewModel.setTopicSections(true)
                assertTrue(awaitItem())
                assertTrue(repository.topicSectionsState.value)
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
}
