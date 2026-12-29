package com.haithamassoli.aywabayan.ui.progress

import androidx.lifecycle.viewModelScope
import com.haithamassoli.aywabayan.core.hifz.HifzDayMode
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.progress.ProgressSpan
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.ui.hifz.localDay
import com.haithamassoli.aywabayan.ui.navigation.HifzRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdRoute
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeWirdRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.wird.WirdShown
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

private const val TODAY = 20_807

private fun reading(from: Int) =
    WirdRecord().after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, List(7) { 10 }), from)

private fun portion(
    paused: Boolean = false,
    total: Int = 4,
) = HifzToday(HifzDayMode.NORMAL, paused, done = 1, total, minutes = 20, runs = emptyList())

private fun shown(
    wird: WirdRecord = WirdRecord(),
    portion: HifzToday? = null,
    hifz: HifzRecord = HifzRecord(started = portion != null),
    known: Int = 0,
) = ProgressNow(WirdShown(wird, TODAY, portion), hifz, known)

internal class ProgressViewModelTest : MainDispatcherTest() {
    @Test
    fun theCardTellsOfTheWirdAndOfThePortionOnlyWithoutOne() {
        assertIs<ProgressToday.Wird>(shown(reading(TODAY), portion()).onDay)
        assertIs<ProgressToday.Hifz>(shown(portion = portion()).onDay)
        assertIs<ProgressToday.Hifz>(shown(portion = portion(paused = true, total = 0)).onDay)
        // A day of rest of the plan asks for nothing, so there is nothing to draw a ring of.
        assertNull(shown(portion = portion(total = 0)).onDay)
        val paused = reading(TODAY - 1).after(WirdCommand.Pause(null), TODAY)
        assertEquals(ProgressToday.WirdPaused, shown(paused, portion()).onDay)
    }

    @Test
    fun theHubsOpenOnTheirProgressOnlyWithSomethingOnIt() {
        val nothing = shown()
        assertFalse(nothing.begun)
        assertEquals(WirdRoute(), nothing.wirdRoute)
        assertEquals(HifzRoute(), nothing.hifzRoute)
        // Begun, and nothing said to be memorized yet.
        assertEquals(HifzRoute(), shown(portion = portion()).hifzRoute)
        assertEquals(HifzRoute(progress = true), shown(portion = portion(), known = 3).hifzRoute)
        assertEquals(WirdRoute(progress = true), shown(reading(TODAY)).wirdRoute)
    }

    @Test
    fun aPlanThatHidesItsNumbersShowsNoneHere() {
        val quiet = HifzRecord(plan = HifzPlan(quiet = true), started = true)
        assertNull(shown(hifz = quiet, known = 42).knownShown)
        assertFalse(shown(hifz = quiet, known = 42).recites)
        assertEquals(42, shown(hifz = HifzRecord(started = true), known = 42).knownShown)
    }

    @Test
    fun anotherSpanWorksOutTheFiguresAlone() =
        runTest {
            // The first of the two in a month before this one, whatever day the test runs on.
            val read =
                listOf(
                    localDay() - 40 to 30,
                    localDay() to 12,
                ).fold(reading(localDay() - 40)) { record, (day, minutes) ->
                    record.after(WirdCommand.Add(day, minutes = minutes), day)
                }
            val viewModel = ProgressViewModel(FakeWirdRepository(read), FakeHifzRepository(), logger)
            backgroundScope.launch { viewModel.history.collect {} }
            val history = viewModel.history.filterNotNull().first()
            assertEquals(MAP_WEEKS, (history.days.size + 6) / 7)
            val before = viewModel.figures.filterNotNull().first()
            assertEquals(12, before.minutes)
            viewModel.choose(ProgressSpan.ALL)
            viewModel.figures.first { it?.minutes == 42 }
            assertSame(history, viewModel.history.value)
            // Its work is on real threads, which would else report to the main dispatcher after the test took it away.
            viewModel.viewModelScope.coroutineContext.job
                .cancelAndJoin()
        }
}
