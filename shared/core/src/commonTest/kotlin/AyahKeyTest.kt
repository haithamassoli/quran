package com.haithamassoli.aywabayan.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AyahKeyTest {
    @Test
    fun formatsAsSurahColonAyah() {
        assertEquals("2:255", AyahKey(2, 255).toString())
        assertEquals("114:6", AyahKey(114, 6).toString())
    }

    @Test
    fun parsesWellFormedKeys() {
        assertEquals(AyahKey(2, 255), AyahKey.parse("2:255"))
        assertEquals(AyahKey(1, 1), AyahKey.parse("1:1"))
        assertEquals(AyahKey(18, 110), AyahKey.parse("  18:110\n"))
        assertEquals(AyahKey(2, 255), AyahKey.parse("002:0255"))
    }

    @Test
    fun parsesArabicIndicDigits() {
        assertEquals(AyahKey(2, 255), AyahKey.parse("٢:٢٥٥"))
        assertEquals(AyahKey(36, 83), AyahKey.parse("۳۶:۸۳"))
    }

    @Test
    fun parseAndToStringRoundTrip() {
        for (surah in Surahs.all) {
            for (ayah in listOf(1, surah.ayahCount)) {
                val key = AyahKey(surah.number, ayah)
                assertEquals(key, AyahKey.parse(key.toString()))
            }
        }
    }

    @Test
    fun rejectsMalformedText() {
        val malformed =
            listOf(
                "",
                " ",
                "2",
                "2:",
                ":5",
                "2:5:1",
                "2-5",
                "a:b",
                "2:b",
                "2 : 5",
                "+2:5",
                "-2:5",
                "2.0:5",
                "2:5x",
                "99999:1",
            )
        for (text in malformed) {
            assertNull(AyahKey.parse(text), "'$text' must not parse")
        }
    }

    @Test
    fun rejectsAyahsThatDoNotExist() {
        assertNull(AyahKey.parse("0:1"))
        assertNull(AyahKey.parse("115:1"))
        assertNull(AyahKey.parse("1:0"))
        assertNull(AyahKey.parse("1:8"))
        assertNull(AyahKey.parse("2:287"))
        assertNull(AyahKey.parse("108:4"))
    }

    @Test
    fun isValidChecksAgainstTheAyahCounts() {
        assertTrue(AyahKey.isValid(1, 7))
        assertFalse(AyahKey.isValid(1, 8))
        assertTrue(AyahKey.isValid(2, 286))
        assertFalse(AyahKey.isValid(2, 287))
        assertFalse(AyahKey.isValid(0, 1))
        assertFalse(AyahKey.isValid(115, 1))
        assertFalse(AyahKey.isValid(5, 0))
        assertFalse(AyahKey.isValid(5, -1))
        assertEquals(TOTAL_AYAHS, Surahs.all.sumOf { surah -> (1..300).count { AyahKey.isValid(surah.number, it) } })
    }

    @Test
    fun ofReturnsNullForMissingAyahs() {
        assertEquals(AyahKey(112, 4), AyahKey.of(112, 4))
        assertNull(AyahKey.of(112, 5))
        assertNull(AyahKey.of(0, 1))
    }

    @Test
    fun constructorRefusesMissingAyahs() {
        assertFailsWith<IllegalArgumentException> { AyahKey(1, 8) }
        assertFailsWith<IllegalArgumentException> { AyahKey(115, 1) }
        assertFailsWith<IllegalArgumentException> { AyahKey(2, 255).copy(ayah = 300) }
    }

    @Test
    fun exposesItsSurah() {
        assertEquals("Al-Baqarah", AyahKey(2, 255).surahInfo.nameTransliterated)
    }

    @Test
    fun ordersByMushafPosition() {
        val shuffled = listOf(AyahKey(2, 10), AyahKey(114, 1), AyahKey(1, 7), AyahKey(2, 2), AyahKey(10, 1))
        assertEquals(
            listOf(AyahKey(1, 7), AyahKey(2, 2), AyahKey(2, 10), AyahKey(10, 1), AyahKey(114, 1)),
            shuffled.sorted(),
        )
    }

    @Test
    fun stepsFromSurahToSurahAndStopsAtTheEndsOfTheMushaf() {
        assertEquals(AyahKey(2, 1), AyahKey(1, 7).next())
        assertEquals(AyahKey(1, 7), AyahKey(2, 1).previous())
        assertNull(AyahKey(114, 6).next())
        assertNull(AyahKey(1, 1).previous())
    }
}
