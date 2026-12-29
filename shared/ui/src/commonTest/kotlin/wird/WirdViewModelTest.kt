package com.haithamassoli.aywabayan.ui.wird

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.ui.reader.OpenPage
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeWirdRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class WirdViewModelTest : MainDispatcherTest() {
    /** The stored last page can be that of another device by then. */
    @Test
    fun aKhatmaIsOfferedThePageOnTheScreen() =
        runTest {
            val settings = FakeSettingsRepository()
            val open = OpenPage()
            settings.lastPageState.value = 100
            val viewModel = WirdViewModel(FakeWirdRepository(), FakeHifzRepository(), settings, open, Logger)
            assertEquals(100, viewModel.state.first { it != null }?.page)
            open.show(50)
            assertEquals(50, viewModel.state.first { it?.page != 100 }?.page)
        }
}
