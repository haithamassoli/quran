package com.haithamassoli.aywabayan.core.text

import kotlin.test.Test
import kotlin.test.assertEquals

class DiacriticsTest {
    @Test
    fun partialDropsSukunAndVowelsBeforeTheirLongLetter() {
        assertEquals("وادخُلي جَنَّتي", Diacritics.partial("وَادْخُلِي جَنَّتِي"))
    }

    @Test
    fun partialKeepsTanweenAndTheVowelOfAShadda() {
        assertEquals("إِنَّ اللَّهَ غَفورٌ رَحيمٌ", Diacritics.partial("إِنَّ اللَّهَ غَفُورٌ رَحِيمٌ"))
    }

    @Test
    fun partialKeepsAVowelBeforeAConsonantalWawOrYeh() {
        assertEquals("وَيَومَ", Diacritics.partial("وَيَوْمَ"))
    }

    @Test
    fun noneKeepsOnlyTheShadda() {
        assertEquals("وادخلي جنّتي", Diacritics.none("وَادْخُلِي جَنَّتِي"))
        assertEquals("هذا", Diacritics.none("هَٰذَا"))
    }
}
