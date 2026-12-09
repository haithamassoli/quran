package io.github.haithamassoli44.quran.ui.settings

import app.cash.turbine.test
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import io.github.haithamassoli44.quran.ui.app.AppViewModel
import io.github.haithamassoli44.quran.ui.testing.FakeDataPack
import io.github.haithamassoli44.quran.ui.testing.FakeSettingsRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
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
            repository.topicSectionsState.value = false
            val viewModel = SettingsViewModel(repository, logger)

            viewModel.blackBackground.test { assertTrue(expectMostRecentItem()) }
            viewModel.topicSections.test { assertFalse(expectMostRecentItem()) }
        }

    @Test
    fun blackBackgroundIsOffAndTopicSectionsOnByDefault() =
        runTest {
            val viewModel = SettingsViewModel(FakeSettingsRepository(), logger)

            viewModel.blackBackground.test { assertFalse(expectMostRecentItem()) }
            viewModel.topicSections.test { assertTrue(expectMostRecentItem()) }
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
    fun togglingTopicSectionsStoresIt() =
        runTest {
            val repository = FakeSettingsRepository()
            val viewModel = SettingsViewModel(repository, logger)

            viewModel.topicSections.test {
                assertTrue(expectMostRecentItem())

                viewModel.setTopicSections(false)
                assertFalse(awaitItem())
                assertFalse(repository.topicSectionsState.value)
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
