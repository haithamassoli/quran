package com.haithamassoli.aywabayan.core.hifz

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HifzHeardTest {
    private val answer = HifzQuestion(HifzQuestionKind.COMPLETE, 300, 300, 300)

    private fun heard(
        read: Iterable<Int>,
        faults: Iterable<Int> = emptyList(),
        question: HifzQuestion = answer,
        words: Int = 20,
    ) = question.heard(words, given = 3, read.toSet(), faults.toSet(), lines = 3)

    @Test
    fun aSlipIsCountedOnceAndWhatWasShownNever() {
        assertEquals(HifzStrength.STRONG, heard(0 until 20).grade)
        // The reader need not say again the words on the screen, nor is a slip in them one.
        assertEquals(HifzStrength.STRONG, heard(3 until 20, listOf(0, 1)).grade)
        assertEquals(HifzStrength.FAIR, heard((3 until 20) - (6..9), 6..9).grade)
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
        assertEquals(HifzStrength.WEAK, heard(3 until 9).grade)
    }

    /** The examiner's sheet: put right is a prompt, given is an opening, and so is an end never reached. */
    @Test
    fun whatWasToldIsNotAlsoAPrompt() {
        val heard = answer.heard(20, 3, (3 until 20).toSet(), setOf(5, 10, 11), lines = 3, told = setOf(10, 11))
        assertEquals(1 to 1, heard.prompts to heard.openings)
        assertEquals(listOf(5, 10, 11), heard.faults)
        assertEquals(0 to 1, heard(3 until 14).run { prompts to openings })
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
