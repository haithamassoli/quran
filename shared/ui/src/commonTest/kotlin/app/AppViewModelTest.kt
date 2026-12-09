package io.github.haithamassoli44.quran.ui.app

import io.github.haithamassoli44.quran.data.pack.DataPackState
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import io.github.haithamassoli44.quran.ui.testing.FakeDataPack
import io.github.haithamassoli44.quran.ui.testing.FakeSettingsRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class AppViewModelTest : MainDispatcherTest() {
    @Test
    fun installsThePackAtStartUp() {
        val pack = FakeDataPack()

        val viewModel = AppViewModel(FakeSettingsRepository(), pack)

        assertEquals(1, pack.installCalls)
        assertEquals(DataPackState.Ready, viewModel.packState.value)
    }

    @Test
    fun reportsAMissingPack() {
        val viewModel = AppViewModel(FakeSettingsRepository(), FakeDataPack(listOf(DataPackState.Missing)))

        assertEquals(DataPackState.Missing, viewModel.packState.value)
    }

    @Test
    fun retryingAFailedInstallChecksThePackAgain() {
        val pack = FakeDataPack(listOf(DataPackState.Failed("disk full"), DataPackState.Ready))
        val viewModel = AppViewModel(FakeSettingsRepository(), pack)
        assertEquals(DataPackState.Failed("disk full"), viewModel.packState.value)

        viewModel.retryPackInstall()

        assertEquals(2, pack.installCalls)
        assertEquals(DataPackState.Ready, viewModel.packState.value)
    }

    @Test
    fun exposesTheStoredThemeAndBackground() {
        val settings = FakeSettingsRepository(ThemeMode.DARK).apply { blackBackgroundState.value = true }

        val viewModel = AppViewModel(settings, FakeDataPack())

        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
        assertEquals(true, viewModel.blackBackground.value)
    }
}
