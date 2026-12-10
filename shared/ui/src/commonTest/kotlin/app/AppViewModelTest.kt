package com.haithamassoli.aywabayan.ui.app

import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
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
