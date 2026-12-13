package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MemorizationTest {
    private val first = WordRef(AyahKey(1, 1), 1)
    private val second = first.copy(word = 2)
    private val next = WordRef(AyahKey(1, 2), 1)
    private val words = listOf(first, second, next)
    private var stored = MemorizationPreferences()

    private fun session() = Memorization(1, words, stored, save = { stored = it })

    @Test
    fun peeksExpireIndependentlyAndRenewOnTap() =
        runTest {
            val practice = session()
            practice.peek(first, this)
            practice.peek(second, this)
            advanceTimeBy(1000)
            practice.peek(first, this)
            advanceTimeBy(1000)
            runCurrent()
            assertTrue(practice.visible(first))
            assertFalse(practice.visible(second))
            advanceTimeBy(1000)
            runCurrent()
            assertFalse(practice.visible(first))
        }

    @Test
    fun stepCompletesPartialAyahAndSkipsRevealedOnes() {
        val practice = session()
        practice.toggle(next.ayah)
        practice.advance()
        assertTrue(practice.visible(first))
        assertFalse(practice.visible(second))
        practice.step(true)
        assertTrue(words.all(practice::visible))
        practice.step(false)
        assertFalse(practice.visible(next))
        assertTrue(practice.visible(second))
        practice.toggle(first.ayah)
        assertFalse(words.any(practice::visible))
    }

    @Test
    fun onlyMarksSurviveResetAndPageChanges() {
        val practice = session()
        practice.marks.toggle(first)
        practice.playing = true
        repeat(words.size) { practice.advance() }
        assertFalse(practice.playing)
        practice.setPageVisible(false)
        assertFalse(words.any(practice::visible))
        assertTrue(session().marks.color(first) == MarkColor.ORANGE)
        session().marks.toggle(first)
        assertTrue(session().marks.color(first) == null)
    }

    @Test
    fun quickTapsMustBeOnTheSameWordToMarkIt() =
        runTest {
            val practice = session()
            val taps = PracticeTaps(practice, this, 300, testScheduler.timeSource)
            taps.tap(PageHit.Word(first))
            assertTrue(practice.visible(first))
            taps.tap(PageHit.Word(second))
            assertTrue(practice.marks.color(second) == null)
            advanceTimeBy(350)
            taps.tap(PageHit.Word(second))
            assertTrue(practice.marks.color(second) == null)
            taps.tap(PageHit.Word(second))
            assertTrue(practice.marks.color(second) == MarkColor.ORANGE)
            practice.marks.set(second, MarkColor.GREEN)
            assertTrue(session().marks.color(second) == MarkColor.GREEN)
            practice.setPageVisible(true)
            assertTrue(words.all(practice::visible))
        }

    @Test
    fun peekedWordsAreToldApartFromRevealedOnes() =
        runTest {
            val practice = session()
            practice.peek(first, this)
            assertTrue(practice.peeking(first))
            practice.toggle(first.ayah)
            assertFalse(practice.peeking(first))
            assertTrue(practice.visible(first))
            practice.choosingColor = next
            assertTrue(practice.peeking(next))
            practice.choosingColor = null
            assertFalse(practice.visible(next))
        }

    @Test
    fun wordStepsMoveOneWordAtATime() {
        stored = MemorizationPreferences(byWord = true)
        val practice = session()
        practice.step(true)
        assertTrue(practice.visible(first))
        assertFalse(practice.visible(second))
        practice.step(true)
        practice.step(true)
        assertTrue(words.all(practice::visible))
        practice.step(false)
        assertFalse(practice.visible(next))
        assertTrue(practice.visible(second))
    }

    @Test
    fun theTourMovesOnOnlyWhenEachGestureIsDone() =
        runTest {
            val practice = session()
            assertEquals(CoachStep.PEEK, practice.tour.step)
            practice.toggle(next.ayah)
            assertEquals(CoachStep.PEEK, practice.tour.step)
            practice.peek(first, this)
            assertEquals(CoachStep.AYAH, practice.tour.step)
            practice.toggle(next.ayah)
            assertEquals(CoachStep.MARK, practice.tour.step)
            practice.marks.toggle(second)
            assertEquals(CoachStep.STEP, practice.tour.step)
            assertFalse(stored.introduced)
            practice.step(true)
            assertNull(practice.tour.step)
            assertTrue(stored.introduced)
            assertNull(session().tour.step)
        }

    @Test
    fun replayingTheTourFromSettingsRestartsItWithoutLosingMarks() {
        stored = MemorizationPreferences(introduced = true)
        val practice = session()
        practice.marks.toggle(first)
        assertNull(practice.tour.step)
        practice.adopt(stored.copy(introduced = false, defaultColor = MarkColor.BLUE))
        assertEquals(CoachStep.PEEK, practice.tour.step)
        assertEquals(MarkColor.ORANGE, practice.marks.color(first))
        practice.marks.toggle(second)
        assertEquals(MarkColor.BLUE, practice.marks.color(second))
    }

    @Test
    fun paceMovesByHalfSecondsWithinBounds() {
        assertEquals(15, paced(10, slower = true))
        assertEquals(5, paced(10, slower = false))
        assertEquals(10, paced(9, slower = true))
        assertEquals(5, paced(9, slower = false))
        assertEquals(5, paced(5, slower = false))
        assertEquals(50, paced(50, slower = true))
        assertEquals("١٫٥", secondsLabel(15))
        assertEquals("٢", secondsLabel(20))
    }

    @Test
    fun theTourAndTheExerciseOutliveWhatRebuildsThePage() =
        runTest {
            val sessions = PracticeSessions({ stored }) { stored = it }
            val page = sessions.of(1, words)
            page.peek(first, this)
            page.toggle(next.ayah)
            assertEquals(CoachStep.MARK, page.tour.step)
            // Back from the settings: the same exercise, with the preferences changed there.
            stored = stored.copy(byWord = true)
            val back = sessions.of(1, words)
            assertSame(page, back)
            assertTrue(back.options.byWord)
            assertTrue(back.visible(next))
            assertFalse(back.peeking(first))
            // A page turn: a fresh exercise, but the tour goes on.
            val turned = sessions.of(2, listOf(WordRef(AyahKey(1, 3), 1)))
            assertFalse(turned.visible(next))
            assertEquals(CoachStep.MARK, turned.tour.step)
            turned.tour.finish()
            assertNull(sessions.of(3, words).tour.step)
        }
}
