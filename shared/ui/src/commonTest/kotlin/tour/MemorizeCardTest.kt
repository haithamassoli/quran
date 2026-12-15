package com.haithamassoli.aywabayan.ui.tour

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_last_hidden
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_marked_feedback
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_unmarked_feedback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class MemorizeCardTest {
    private val word = WordKey(ayah = 3, index = 1)

    @Test
    fun everyWordStartsHidden() {
        val card = MemorizeCard()

        MemorizeCard.AYAHS.forEach { assertFalse(card.isOpen(it)) }
        assertFalse(card.isShown(word))
    }

    @Test
    fun aPeekShowsOneWordInTheTintUntilItEnds() {
        val card = MemorizeCard()
        card.peek(word)

        assertTrue(card.isShown(word))
        assertTrue(card.isPeeking(word))
        assertFalse(card.isShown(WordKey(ayah = 3, index = 0)))

        card.endPeek()
        assertNull(card.peek)
        assertFalse(card.isShown(word))
    }

    @Test
    fun aPinnedAyahShowsItsWordsWithoutCountingAsAPeek() {
        val card = MemorizeCard()
        card.togglePin(3)
        card.peek(word)

        assertTrue(card.isShown(word))
        assertFalse(card.isPeeking(word))

        card.togglePin(3)
        card.endPeek()
        assertFalse(card.isOpen(3))
    }

    @Test
    fun markingTwiceRemovesTheMark() {
        val card = MemorizeCard()
        card.toggleMark(word)
        assertEquals(setOf(word), card.marked)
        assertEquals(Res.string.tour_memorize_marked_feedback, card.feedback)

        card.toggleMark(word)
        assertEquals(emptySet(), card.marked)
        assertEquals(Res.string.tour_memorize_unmarked_feedback, card.feedback)
    }

    @Test
    fun plusShowsTheAyahsInOrderAndStopsAtTheLast() {
        val card = MemorizeCard()
        card.showNext()
        assertTrue(card.isOpen(2))
        assertFalse(card.isOpen(3))

        repeat(5) { card.showNext() }
        assertEquals(MemorizeCard.AYAHS.size, card.revealed)
        MemorizeCard.AYAHS.forEach { assertTrue(card.isOpen(it)) }
    }

    @Test
    fun minusHidesTheLastShownAyahAndThePinnedOnes() {
        val card = MemorizeCard()
        card.showNext()
        card.togglePin(4)
        card.hideLast()

        assertEquals(0, card.revealed)
        assertFalse(card.isOpen(2))
        assertFalse(card.isOpen(4))
        assertEquals(Res.string.tour_memorize_last_hidden, card.feedback)

        card.hideLast()
        assertEquals(0, card.revealed)
    }
}
