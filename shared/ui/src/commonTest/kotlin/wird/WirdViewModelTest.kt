package com.haithamassoli.aywabayan.ui.wird

import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdLate
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdWay
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.ui.hifz.localDay
import com.haithamassoli.aywabayan.ui.reader.OpenPage
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeWirdRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class WirdViewModelTest : MainDispatcherTest() {
    /** Its record is worked out on another thread, which would report to a main one that is gone after the test. */
    private suspend fun WirdViewModel.end() = viewModelScope.coroutineContext.job.cancelAndJoin()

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
            viewModel.end()
        }

    /** The page is opened several times a day, and each time as it was left. */
    @Test
    fun todayOpensAsItWasLaidOutLast() =
        runTest {
            val settings = FakeSettingsRepository()
            val open = { WirdViewModel(FakeWirdRepository(), FakeHifzRepository(), settings, OpenPage(), Logger) }
            val first = open()
            first.layOut(byPrayer = true)
            first.byPrayer.first { it }
            first.end()
            val second = open()
            assertEquals(true, second.byPrayer.value)
            second.end()
        }

    /** What «عدّل الخطة» offers is the state's own, and adopting either brings the khatma back in order. */
    @Test
    fun aLateKhatmaOffersItsWaysUntilOneIsAdopted() =
        runTest {
            val today = localDay()
            val plan = WirdCommand.Khatma(WirdKhatmaPlan(end = today + 11), today - 18)
            val record = WirdRecord().after(plan, today - 18)
            for (way in listOf<(WirdLate) -> WirdWay?>({ it.raise }, { it.move })) {
                val wird = FakeWirdRepository(record)
                val viewModel =
                    WirdViewModel(wird, FakeHifzRepository(), FakeSettingsRepository(), OpenPage(), Logger)
                val chosen =
                    assertNotNull(
                        viewModel.state
                            .first { it?.late != null }
                            ?.late
                            ?.let(way),
                    )
                viewModel.send(chosen.command)
                val after =
                    assertNotNull(
                        viewModel.state
                            .first { it != null && it.late == null }
                            ?.record
                            ?.khatma,
                    )
                assertEquals(chosen.end to chosen.rate, after.end to after.rate)
                assertEquals(record.khatma?.read, after.read)
                viewModel.end()
            }
        }
}
