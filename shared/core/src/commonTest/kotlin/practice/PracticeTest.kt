package com.haithamassoli.aywabayan.core.practice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PracticeTest {
    @Test
    fun fadingTracksEachVerseAcrossRounds() {
        val items = (0..8).mapNotNull { repeatStep(4, 5, 2, 2, it) }
        assertEquals(listOf(4, 4, 5, 5, 4, 4, 5, 5), items.map { it.ayah })
        assertEquals(RepeatStep(4, 1, 1, 1.0), items.first())
        assertEquals(RepeatStep(5, 2, 2, 0.0), items.last())
        val fractions = items.filter { it.ayah == 5 }.map { it.visibleFraction }
        assertTrue(fractions.zipWithNext().all { (a, b) -> a > b })
        assertEquals(1.0, repeatStep(1, 1, 1, 1, 0)?.visibleFraction)
        assertNull(repeatStep(1, 5, 5, 3, 75))
        assertFailsWith<IllegalArgumentException> { repeatStep(1, 5, 0, 2, 0) }
    }

    @Test
    fun aPartnerIsAlikeAndNoExactRefrain() {
        val partners = QuizPartners(listOf("واحد", "أ ب ج", "أ ب د", "أ ب ج"))
        assertEquals(listOf(null, 2, 1, 2), (0..3).map(partners::of))
        assertNull(QuizPartners(listOf("أ", "أ")).of(0))
    }

    @Test
    fun incidentalHintsDoNotBecomeWeaknesses() {
        assertFalse(weaknessDue(1, 1, false))
        assertTrue(weaknessDue(2, 0, false))
        assertTrue(weaknessDue(0, 2, false))
        assertTrue(weaknessDue(0, 0, true))
    }
}
