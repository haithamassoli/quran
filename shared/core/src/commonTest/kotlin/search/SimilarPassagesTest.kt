package com.haithamassoli.aywabayan.core.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SimilarPassagesTest {
    @Test
    fun repeatsComeFirstInMushafOrderAndCommonWordsAloneDoNotMatch() {
        val index = SimilarPassages(listOf("أول ثاني ثالث", "أول ثاني آخر", "أَوَّل ثاني ثالث", "أول", "أول ثاني ثالث"))
        assertEquals(listOf(2, 4, 1), index.matches(0))
        assertTrue(index.matches(3).isEmpty())
    }

    @Test
    fun isolatedEndingIsNotEnoughAndSingleWordRepeatsWork() {
        val index = SimilarPassages(listOf("أ ب ج د هـ و", "س ص ع ل ه و", "الم", "الٓمٓ"))
        assertTrue(index.matches(0).isEmpty())
        assertEquals(listOf(3), index.matches(2))
    }

    @Test
    fun keepsPrintedWordsAndIgnoresPauseAndQuarterSignsOnly() {
        val first = "۞ كلمةۖ ثانية"
        val result = comparePassages(first, "كلمة ثانية")
        assertTrue(result.identical)
        assertEquals(first, result.first.joinToString(" ") { it.text })
        assertFalse(comparePassages("كَلِمة", "كِلْمة").identical)
    }

    @Test
    fun bothSidesOfAReversalAreHiddenButTheSuffixIsNot() {
        val diff = comparePassages("أ ب ج د هـ و", "أ د هـ ب ج و")
        val flags = listOf(false, true, true, true, true, false)
        assertEquals(flags, diff.first.map { it.different })
        assertEquals(flags, diff.second.map { it.different })
    }

    /** The word after «رغدا» picks the form of its tanween, and the one before «نغفر» doubles its first letter. */
    @Test
    fun whatTheNextWordChangesInTheSpellingIsNoDifference() {
        assertTrue(comparePassages("رَغَدٗا نَّغۡفِرۡ سَمِيعَۢا", "رَغَدًا نَغۡفِرۡۖ سَمِيعًا").identical)
        assertFalse(comparePassages("رَغَدٗا", "رَغَدٞ").identical)
    }

    @Test
    fun insertionDoesNotShiftTheRestOfTheAyah() {
        val diff = comparePassages("أ ب ب ج", "أ ب ج")
        assertEquals(listOf(false, false, true, false), diff.first.map { it.different })
        assertTrue(diff.second.none { it.different })
    }
}
