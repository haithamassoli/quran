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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MemorizationTest {
    private val first = WordRef(AyahKey(1, 1), 1)
    private val second = first.copy(word = 2)
    private val next = WordRef(AyahKey(1, 2), 1)
    private val words = listOf(first, second, next)
    private var stored = MemorizationPreferences()

    private fun session() = Memorization(1, words, stored) { stored = it }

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
        practice.toggleMark(first)
        practice.playing = true
        repeat(words.size) { practice.advance() }
        assertFalse(practice.playing)
        practice.setPageVisible(false)
        assertFalse(words.any(practice::visible))
        assertTrue(session().markColor(first) == MarkColor.ORANGE)
        session().toggleMark(first)
        assertTrue(session().markColor(first) == null)
    }

    @Test
    fun quickTapsMustBeOnTheSameWordToMarkIt() =
        runTest {
            val practice = session()
            val taps = PracticeTaps(practice, this, 300, testScheduler.timeSource)
            taps.tap(PageHit.Word(first))
            assertTrue(practice.visible(first))
            taps.tap(PageHit.Word(second))
            assertTrue(practice.markColor(second) == null)
            advanceTimeBy(350)
            taps.tap(PageHit.Word(second))
            assertTrue(practice.markColor(second) == null)
            taps.tap(PageHit.Word(second))
            assertTrue(practice.markColor(second) == MarkColor.ORANGE)
            practice.mark(second, MarkColor.GREEN)
            assertTrue(session().markColor(second) == MarkColor.GREEN)
            practice.setPageVisible(true)
            assertTrue(words.all(practice::visible))
        }
}
