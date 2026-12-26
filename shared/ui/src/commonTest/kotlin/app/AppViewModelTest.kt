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
    fun closingTheTourRemembersTheChoiceAcrossLaunches() {
        val settings = FakeSettingsRepository()
        val first = AppViewModel(settings, FakeDataPack())
        assertEquals(false, first.tourCompleted.value)
        first.completeTour()
        assertEquals(true, first.tourCompleted.value)
        assertEquals(true, AppViewModel(settings, FakeDataPack()).tourCompleted.value)
    }

    @Test
    fun theNewsShowsOnceToAReaderFromBeforeItAndNeverToANewOne() {
        val settings = FakeSettingsRepository()
        val new = AppViewModel(settings, FakeDataPack())
        assertEquals(false, new.newsDue)
        new.completeTour()
        assertEquals(false, new.newsDue)
        assertEquals(false, AppViewModel(settings, FakeDataPack()).newsDue)

        // Finished the tour with a version that had no news.
        val old = FakeSettingsRepository().apply { tourCompleted.value = true }
        val updated = AppViewModel(old, FakeDataPack())
        assertEquals(true, updated.newsDue)
        // Not closed yet, or a launch that led elsewhere: they wait.
        assertEquals(true, AppViewModel(old, FakeDataPack()).newsDue)
        old.memorizationOpen.value = true
        assertEquals(false, AppViewModel(old, FakeDataPack()).newsDue)
        old.memorizationOpen.value = false
        updated.seeNews()
        assertEquals(false, AppViewModel(old, FakeDataPack()).newsDue)
    }

    @Test
    fun failedWriteDoesNotTrapTheReaderInTheTour() {
        val settings = FakeSettingsRepository().apply { failTourWrite = true }
        val app = AppViewModel(settings, FakeDataPack())
        app.completeTour()
        assertEquals(true, app.tourCompleted.value)
        assertEquals(false, AppViewModel(settings, FakeDataPack()).tourCompleted.value)
    }

    @Test
    fun exposesTheStoredThemeAndBackground() {
        val settings = FakeSettingsRepository(ThemeMode.DARK).apply { blackBackgroundState.value = true }
        settings.whiteBackground.value = true

        val viewModel = AppViewModel(settings, FakeDataPack())

        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
        assertEquals(true, viewModel.blackBackground.value)
        assertEquals(true, viewModel.whiteBackground.value)
    }

    @Test
    fun theNextLaunchOpensOnTheListeningScreenUntilItCloses() {
        val settings = FakeSettingsRepository()
        assertEquals(false, AppViewModel(settings, FakeDataPack()).reopenListening)
        AppViewModel(settings, FakeDataPack()).listeningScreen.onChange(true)
        assertEquals(true, AppViewModel(settings, FakeDataPack()).reopenListening)
        AppViewModel(settings, FakeDataPack()).listeningScreen.onChange(false)
        assertEquals(false, AppViewModel(settings, FakeDataPack()).reopenListening)
    }

    @Test
    fun theNextLaunchOpensNoSessionThatALinkOpened() {
        val saved = mutableListOf<Boolean>()
        val session = LentSession { saved += it }
        session.lend()
        session.onChange(true)
        // The reader came back from another screen, which reports the session again.
        session.onChange(true)
        assertEquals(emptyList(), saved)
        session.onChange(false)
        // Now the reader opens it.
        session.onChange(true)
        assertEquals(listOf(false, true), saved)
    }
}
