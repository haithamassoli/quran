package io.github.haithamassoli44.quran.ui.settings

import app.cash.turbine.test
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import io.github.haithamassoli44.quran.ui.AppViewModel
import io.github.haithamassoli44.quran.ui.testing.FakeSettingsRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SettingsViewModelTest : MainDispatcherTest() {
    @Test
    fun showsTheStoredTheme() =
        runTest {
            val viewModel = SettingsViewModel(FakeSettingsRepository(ThemeMode.SEPIA), logger)

            viewModel.themeMode.test {
                assertEquals(ThemeMode.SEPIA, expectMostRecentItem())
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

                viewModel.setThemeMode(ThemeMode.SEPIA)
                assertEquals(ThemeMode.SEPIA, awaitItem())
                assertEquals(ThemeMode.SEPIA, repository.stored)
            }
        }

    @Test
    fun theAppFollowsAThemePickedInSettings() =
        runTest {
            val repository = FakeSettingsRepository(ThemeMode.LIGHT)
            val appViewModel = AppViewModel(repository)
            val settingsViewModel = SettingsViewModel(repository, logger)

            assertEquals(ThemeMode.LIGHT, appViewModel.themeMode.value)

            settingsViewModel.setThemeMode(ThemeMode.DARK)

            assertEquals(ThemeMode.DARK, appViewModel.themeMode.value)
        }
}
