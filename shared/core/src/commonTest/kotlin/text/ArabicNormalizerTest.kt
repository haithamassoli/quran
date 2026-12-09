package io.github.haithamassoli44.quran.core.text

import io.github.haithamassoli44.quran.core.Surahs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArabicNormalizerTest {
    private fun normalize(text: String) = ArabicNormalizer.normalize(text)

    @Test
    fun stripsTashkeel() {
        assertEquals("محمد", normalize("مُحَمَّدٌ"))
        assertEquals("الفرقان", normalize("الْفُرْقَانِ"))
        assertEquals("يوسف", normalize("يُوسُفَ"))
    }

    @Test
    fun stripsEveryHarakaAndTanween() {
        // fathatan .. sukun, then the extended vowel signs up to U+065F
        val marks = ('ً'..'ٟ').joinToString("")
        assertEquals("بت", normalize("ب${marks}ت"))
    }

    @Test
    fun stripsTatweel() {
        assertEquals("الرحمن", normalize("الرحـــمن"))
    }

    @Test
    fun stripsSuperscriptAlefAndQuranicAnnotationMarks() {
        // dagger alef, as in the Uthmani spelling of the name of surah 55
        assertEquals("الرحمن", normalize("ٱلرَّحْمَٰن"))
        // small high ligatures, pause marks, end of ayah, rub el hizb, sajdah sign
        val annotation = ('ۖ'..'ۭ').joinToString("")
        assertEquals("نور", normalize("ن${annotation}ور"))
        val signs = ('ؐ'..'ؚ').joinToString("") + ('࣓'..'ࣿ').joinToString("")
        assertEquals("نور", normalize("نو${signs}ر"))
    }

    @Test
    fun unifiesAlefVariants() {
        assertEquals("ابراهيم", normalize("إبراهيم"))
        assertEquals("الانعام", normalize("الأنعام"))
        assertEquals("ال عمران", normalize("آل عمران"))
        assertEquals("الفاتحه", normalize("ٱلفاتحة"))
        assertEquals("اااا", normalize("أإآٱ"))
    }

    @Test
    fun unifiesAlefMaqsuraWithYeh() {
        assertEquals("الاعلي", normalize("الأعلى"))
        assertEquals("الضحي", normalize("الضحى"))
        // Persian yeh
        assertEquals("يس", normalize("یس"))
    }

    @Test
    fun unifiesTehMarbutaWithHeh() {
        assertEquals("البقره", normalize("البقرة"))
        assertEquals("الزلزله", normalize("الزلزلة"))
    }

    @Test
    fun unifiesPersianKeheh() {
        assertEquals("الكهف", normalize("الکهف"))
    }

    @Test
    fun keepsHamzaOnWawAndYehAndBareHamza() {
        assertEquals("المؤمنون", normalize("المؤمنون"))
        assertEquals("المائده", normalize("المائدة"))
        assertEquals("الشعراء", normalize("الشعراء"))
    }

    @Test
    fun vocalisedAndPlainSpellingsNormaliseToTheSameText() {
        assertEquals(normalize("البقرة"), normalize("ٱلْبَقَرَة"))
        assertEquals(normalize("الاخلاص"), normalize("الإِخْلَاص"))
        assertEquals(normalize("الاعلى"), normalize("الأَعْلَىٰ"))
    }

    @Test
    fun collapsesWhitespaceAndDropsInvisibleCharacters() {
        assertEquals("ال عمران", normalize("  آل \t\n عمران  "))
        assertEquals("النور", normalize("‏الن‌ور﻿"))
        assertEquals("", normalize("   "))
        assertEquals("", normalize(""))
        assertEquals("", normalize("َـ"))
    }

    @Test
    fun leavesOtherScriptsAndDigitsAlone() {
        assertEquals("Al-Baqarah 2", normalize("Al-Baqarah 2"))
        assertEquals("٢٥٥", normalize("٢٥٥"))
    }

    @Test
    fun isIdempotent() {
        for (surah in Surahs.all) {
            val once = normalize(surah.nameArabic)
            assertEquals(once, normalize(once))
        }
    }

    @Test
    fun recognisesArabicCharacters() {
        assertTrue(ArabicNormalizer.isArabic('ب'))
        assertTrue(ArabicNormalizer.isArabic('ٱ'))
        assertFalse(ArabicNormalizer.isArabic('b'))
        assertFalse(ArabicNormalizer.isArabic('2'))
        assertFalse(ArabicNormalizer.isArabic(' '))
    }
}
