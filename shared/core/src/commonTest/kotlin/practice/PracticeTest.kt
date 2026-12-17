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
    fun quizzesStayInsideTheirRangeAndSkipExactRefrains() {
        val texts = listOf("واحد", "أ ب ج", "أ ب د", "أ ب ج")

        fun prompts(kind: String) = quizOrder(kind, texts, listOf(1, 1, 2, 2), listOf(0, 0, 2, -1, 4)).sorted()
        assertEquals(listOf(1, 2, 3), prompts("complete"))
        assertEquals(listOf(0, 1, 2), prompts("next"))
        assertEquals(texts.indices.toList(), prompts("random"))
        assertEquals(listOf(1), prompts("bridge"))
        val similar = prompts("similar")
        assertEquals(2, similar.size)
        assertTrue(3 in similar && (1 in similar || 2 in similar))
        assertEquals(2, quizSimilar(texts, 1))
        assertEquals(-1, quizSimilar(texts, 0))
        assertEquals(listOf(0, 2), prompts("weak"))
        assertTrue(quizOrder("next", listOf("أ"), listOf(1), emptyList()).isEmpty())
        assertTrue(quizOrder("similar", listOf("أ", "أ"), listOf(1, 1), emptyList()).isEmpty())
    }

    @Test
    fun aDeckSharesOneIndexAndFindsTheSamePartnersAsEachAnswerAlone() {
        val texts =
            listOf(
                "واحد",
                "أ ب ج",
                "أ ب د",
                "أ ب ج",
                "قل هو الله أحد الله الصمد",
                "قل هو الله أحد لم يلد",
                "إن الله غفور رحيم",
                "إن الله سميع عليم",
                "إن الله غفور رحيم",
            )
        val partners = QuizPartners(texts)
        for (index in -1..texts.size) assertEquals(quizSimilar(texts, index), partners.of(index), "prompt $index")
        assertEquals(2, partners.of(1))
        assertEquals(-1, partners.of(0))
    }

    @Test
    fun aShortQuizSamplesWithoutReplacementButReviewKeepsEveryWeakSpot() {
        val texts = List(50) { "أ ب" }
        val pages = List(50) { 1 }
        val weak = texts.indices.toList()
        val random = quizOrder("random", texts, pages, weak)
        assertEquals(10, random.distinct().size)
        assertEquals(weak, quizOrder("weak", texts, pages, weak).sorted())
    }

    @Test
    fun incidentalHintsDoNotBecomeWeaknesses() {
        assertFalse(weaknessDue(1, 1, false))
        assertTrue(weaknessDue(2, 0, false))
        assertTrue(weaknessDue(0, 2, false))
        assertTrue(weaknessDue(0, 0, true))
    }

    @Test
    fun suggestedPagesAreDisjointAndEndAtTheLastPage() {
        assertEquals(DailyPages(listOf(595, 596), emptyList(), emptyList()), dailyPages(595, 2, 3, 2, 0))
        assertEquals(DailyPages(listOf(601, 602), listOf(598, 599, 600), listOf(595, 596)), dailyPages(595, 2, 3, 2, 3))
        val after = (5..15).map { dailyPages(595, 2, 3, 2, it) }
        assertTrue(after.all { it.fresh.isEmpty() && it.near == listOf(602, 603, 604) })
        assertEquals((595..601).toSet(), after.flatMap { it.far }.toSet())
        assertEquals(listOf(604), dailyPages(604, 2, 0, 10, 0).fresh)
        assertTrue(dailyPages(604, 2, 0, 0, Int.MAX_VALUE).far.isEmpty())
        assertEquals(listOf(3, 4), dailyPages(1, 2, 0, 2, 3).far)
    }
}
