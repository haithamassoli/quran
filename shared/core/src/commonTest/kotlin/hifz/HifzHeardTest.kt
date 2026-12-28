package com.haithamassoli.aywabayan.core.hifz

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HifzHeardTest {
    private val answer = HifzQuestion(HifzQuestionKind.COMPLETE, 300, 300, 300)

    private fun heard(
        read: Iterable<Int>,
        faults: Iterable<Int> = emptyList(),
        question: HifzQuestion = answer,
        words: Int = 20,
    ) = question.heard(listOf(words), given = 3, read.toSet(), faults.toSet(), lines = 3)

    @Test
    fun aSlipIsCountedOnceAndWhatWasShownNever() {
        assertEquals(HifzStrength.STRONG, heard(0 until 20).grade)
        // The reader need not say again the words on the screen, nor is a slip in them one.
        assertEquals(HifzStrength.STRONG, heard(3 until 20, listOf(0, 1)).grade)
        // The engine names the first word of a phrase left out, and the whole phrase is marked.
        val gap = heard((3 until 20) - (6..12), listOf(6))
        assertEquals(HifzStrength.FAIR, gap.grade)
        assertEquals((6..12).toList() to emptyList(), gap.faults to gap.unheard)
        assertEquals(1 to 0, gap.prompts to gap.openings)
        // One said as another is that word alone: those the engine then missed are no mistake.
        val changed =
            answer.heard(
                listOf(20),
                3,
                (3 until 20).toSet() - (6..8),
                emptySet(),
                lines = 3,
                changed = setOf(6),
            )
        assertEquals(listOf(6) to listOf(7, 8), changed.faults to changed.unheard)
        // Also when it begins in the words on the screen.
        assertEquals((3..6).toList(), heard(setOf(0, 1) + (7 until 20), listOf(2)).faults)
        assertEquals(HifzStrength.WEAK, heard(3 until 20, listOf(5, 9, 14)).grade)
    }

    /** A noise, or a reader who said nothing, is asked again and not failed. */
    @Test
    fun tooLittleHeardIsNoAnswer() {
        assertNull(heard(emptyList()).grade)
        assertNull(heard(listOf(0, 1, 2, 3)).grade)
        // An answer of one word is heard whole.
        assertEquals(HifzStrength.STRONG, heard(listOf(3), words = 4).grade)
    }

    @Test
    fun anAnswerLeftShortIsNotAWholeOne() {
        val half = heard(3 until 14)
        assertEquals(HifzStrength.FAIR, half.grade)
        assertEquals((14 until 20).toList(), half.unheard)
        assertEquals(HifzStrength.LOST, heard(3 until 9).grade)
        // Its two ends are not the answer.
        assertEquals(HifzStrength.LOST, heard(listOf(3, 4, 18, 19), listOf(5)).grade)
        // Nor is what follows the last word a phrase left out.
        assertEquals(listOf(13), heard(3 until 13, listOf(13)).faults)
    }

    /** The end of the take: neither a jump of the tracker to the last word nor a pause before it is one. */
    @Test
    fun anAnswerIsOverAtTheEndOfWhatWasAskedAndNotBefore() {
        fun over(
            read: Iterable<Int>,
            question: HifzQuestion = answer,
            lines: Int = 3,
        ) = question.recitedThrough(words = 20, given = 3, read.toSet(), lines)
        assertTrue(over(3 until 20))
        assertTrue(over((3 until 20) - (7..8)))
        // Two of ten are as many as a whole answer may lack.
        assertTrue(answer.recitedThrough(words = 13, given = 3, (3 until 13).toSet() - setOf(5, 6), lines = 3))
        assertFalse(over(3 until 19))
        assertFalse(over(listOf(3, 4, 19)))
        assertTrue(answer.recitedThrough(words = 8, given = 4, setOf(4, 5, 7), lines = 3))
        // Of an ayah longer than the lines asked for, their end is enough.
        val long = HifzQuestion(HifzQuestionKind.CONTINUE, 288, 288, 288)
        val asked = long.askedWords(words = 20, given = 3, lines = 3)
        assertTrue(asked.last < 19 && over(asked, long))
        assertEquals(3..19, answer.askedWords(words = 20, given = 3, lines = 3))
    }

    /** The examiner's sheet: put right is a prompt, given is an opening, and so is an end never reached. */
    @Test
    fun whatWasToldIsNotAlsoAPrompt() {
        val heard = answer.heard(listOf(20), 3, (3 until 20).toSet(), setOf(5, 10, 11), lines = 3, told = setOf(10, 11))
        assertEquals(1 to 1, heard.prompts to heard.openings)
        assertEquals(listOf(5, 10, 11), heard.faults)
        assertEquals(0 to 1, heard(3 until 14).run { prompts to openings })
    }

    /** Of an answer over several ayahs only those that went wrong are gone over again, not the one it begins with. */
    @Test
    fun aMistakeIsHeldAgainstItsOwnAyah() {
        val question = HifzQuestion(HifzQuestionKind.CONTINUE, 300, 300, 302)

        fun ayahs(
            read: Iterable<Int>,
            faults: Set<Int> = emptySet(),
            told: Set<Int> = emptySet(),
        ) = question.heard(listOf(10, 10, 10), 3, read.toSet(), faults, lines = 15, told = told).ayahs
        assertEquals(emptyList(), ayahs(3 until 30))
        assertEquals(listOf(301), ayahs(3 until 30, setOf(12, 19)))
        // Words given weigh more than a slip put right.
        assertEquals(listOf(302), ayahs(3 until 30, setOf(5, 20), told = setOf(20)))
        // Left short: where the reader stopped, and not all that would have followed.
        assertEquals(listOf(301), ayahs(3 until 15))
        assertEquals(listOf(302), ayahs((3 until 20) - 6))
    }

    /** «أكمل ٣ أسطر» of the longest ayah, a page of it: the rest is neither asked for nor missed. */
    @Test
    fun onlyTheLinesAskedForAreExpected() {
        val debt = ayahIndex(2, 282)
        val question = HifzQuestion(HifzQuestionKind.CONTINUE, debt, debt, debt)
        val heard = heard(3 until 30, question = question, words = 128)
        assertEquals(HifzStrength.STRONG, heard.grade)
        assertTrue(heard.unheard.isEmpty())
    }
}
