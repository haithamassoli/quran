package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.practice.Reciters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** «التكرار» as [ListeningController] plays it; what comes after each ayah is ListeningRepeat's own test. */
@OptIn(ExperimentalCoroutinesApi::class)
class RepeatingTest {
    private val library = TestLibrary()
    private val player = TestPlayer()

    private fun TestScope.controller() =
        ListeningController(library, backgroundScope, createPlayer = { player }) { it }.also { runCurrent() }

    private fun repeatOf(
        scope: RepeatScope,
        from: AyahKey,
        to: AyahKey = from,
        times: Int = 2,
    ) = ListeningRepeat(scope, from, to, times)

    @Test
    fun aRepeatedPassageGoesBackInTheSameFileAndThenStops() =
        runTest {
            // Ayah 3 shares the stretch of ayah 2: at the end of the passage the voice still goes back.
            library.missing += AyahKey(1, 3)
            val controller = controller()
            controller.selectReciter(Reciters.require(SURAH_RECITER))
            controller.selectSurah(1)
            controller.selectAyah(2)
            runCurrent()
            val starts = player.speeds.size
            val passage = repeatOf(RepeatScope.PASSAGE, AyahKey(1, 2), AyahKey(1, 3))
            controller.setRepeat(passage)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals(AyahKey(1, 2), controller.state.value.key)
            assertEquals(
                2,
                controller.state.value.repeat
                    ?.round,
            )
            assertTrue(controller.state.value.heard)
            // Going back loads nothing again.
            assertEquals(1, player.returns)
            assertEquals(starts, player.speeds.size)
            player.end()
            runCurrent()
            val done = controller.state.value
            assertFalse(done.playing)
            assertEquals(AyahKey(1, 2), done.key)
            assertEquals(null, done.repeat)
            assertEquals(passage.copy(round = 2), done.repeated)
        }

    @Test
    fun aRepeatedSurahIsNotFollowedByTheNextOneAndATimerStillEndsIt() =
        runTest {
            val controller = controller()
            controller.playFrom(AyahKey(112, 4))
            controller.setRepeat(
                repeatOf(RepeatScope.SURAH, AyahKey(112, 1), AyahKey(112, 4), ListeningRepeat.ENDLESS),
            )
            runCurrent()
            player.end()
            runCurrent()
            assertEquals("husary/112:1", player.path)
            assertTrue(controller.state.value.playing)
            controller.selectAyah(4)
            controller.setTimer(SleepTimer.END_SURAH)
            runCurrent()
            player.end()
            runCurrent()
            val stopped = controller.state.value
            assertFalse(stopped.playing)
            // The repeat waits with the voice; only a complete one is told.
            assertEquals(3, stopped.repeat?.round)
            assertEquals(null, stopped.repeated)
        }

    @Test
    fun aPassageChosenNearTheEndOfItsSurahEndsWithIt() =
        runTest {
            val controller = controller()
            controller.playFrom(AyahKey(112, 3))
            runCurrent()
            assertEquals(3..4, RepeatDraft.of(controller.state.value).run { from..to })
        }

    @Test
    fun aNewCountInThePickerKeepsAPageThatIsRepeated() =
        runTest {
            val controller = controller()
            controller.playFrom(AyahKey(113, 1))
            controller.setRepeat(repeatOf(RepeatScope.PAGE, AyahKey(112, 1), AyahKey(114, 6)))
            runCurrent()
            val state = controller.state.value
            val draft = RepeatDraft.of(state)
            assertEquals(state.repeat?.copy(times = 5), draft.copy(times = 5).repeat(state))
            assertEquals(AyahKey(113, 2), draft.startingAt(2).repeat(state).from)
            // Complete by the time it is confirmed, it is the page still, on a screen that was made again too.
            val complete = state.copy(repeat = null)
            assertEquals(AyahKey(114, 6), draft.repeat(complete).to)
            assertEquals(AyahKey(114, 6), RepeatDraft.restored(draft.saved()).repeat(complete).to)
            // A voice chosen meanwhile without a surah of the page leaves the one that is heard.
            val partial = state.reciter.copy(partial = state.reciter.surahs - 112)
            assertEquals(AyahKey(113, 1), draft.repeat(complete.copy(reciter = partial)).from)
        }

    @Test
    fun anAyahAskedForAloneIsNotThePageThatHasOnlyIt() =
        runTest {
            val controller = controller()
            controller.playFrom(AyahKey(4, 176))
            controller.setRepeat(repeatOf(RepeatScope.PAGE, AyahKey(4, 176), AyahKey(5, 2)))
            runCurrent()
            val state = controller.state.value
            assertEquals(AyahKey(5, 2), RepeatDraft.of(state).repeat(state).to)
            val draft = RepeatDraft.of(state, 176)
            for (alone in listOf(draft, RepeatDraft.restored(draft.saved()))) {
                assertEquals(RepeatScope.AYAH, alone.repeat(state).scope)
                assertEquals(AyahKey(4, 176), alone.repeat(state).to)
            }
            // Page 48.
            val page = state.copy(key = AyahKey(2, 282), repeat = repeatOf(RepeatScope.PAGE, AyahKey(2, 282)))
            assertEquals(RepeatScope.PAGE, RepeatDraft.of(page).repeat(page).scope)
            assertEquals(RepeatScope.AYAH, RepeatDraft.of(page, 282).repeat(page).scope)
        }

    @Test
    fun aRepeatEndsWhereTheReaderLeavesIt() =
        runTest {
            val controller = controller()
            controller.playFrom(AyahKey(18, 54))
            controller.setRepeat(repeatOf(RepeatScope.AYAH, AyahKey(18, 54), times = 3))
            controller.nextAyah()
            runCurrent()
            assertEquals(
                AyahKey(18, 55),
                controller.state.value.repeat
                    ?.from,
            )
            // Asked for from outside, the voice goes to the passage.
            controller.setRepeat(repeatOf(RepeatScope.PASSAGE, AyahKey(18, 60), AyahKey(18, 62)))
            runCurrent()
            assertEquals("husary/18:60", player.path)
            assertEquals(60..62, controller.state.value.reach)
            // Another surah ends it, on the same page too, however it is asked for.
            controller.playFrom(AyahKey(112, 1))
            controller.setRepeat(repeatOf(RepeatScope.PAGE, AyahKey(112, 1), AyahKey(114, 6)))
            controller.playFrom(AyahKey(114, 1))
            assertEquals(null, controller.state.value.repeat)
            controller.playFrom(AyahKey(112, 1))
            controller.setRepeat(repeatOf(RepeatScope.PAGE, AyahKey(112, 1), AyahKey(114, 6)))
            controller.nextSurah()
            runCurrent()
            assertEquals(AyahKey(113, 1), controller.state.value.key)
            assertEquals(null, controller.state.value.repeat)
        }
}
