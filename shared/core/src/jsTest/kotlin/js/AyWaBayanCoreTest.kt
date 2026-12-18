package com.haithamassoli.aywabayan.core.js

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull

class AyWaBayanCoreTest {
    @Test
    fun exposesTheTotals() {
        assertEquals(114, TOTAL_SURAHS)
        assertEquals(6236, TOTAL_AYAHS)
    }

    @Test
    fun getSurahsReturnsAFreshArrayOfAllSurahs() {
        val surahs = getSurahs()
        assertEquals(114, surahs.size)
        assertEquals(6236, surahs.sumOf { it.ayahCount })
        assertNotSame(surahs, getSurahs())
        assertEquals(setOf("makkah", "madinah"), surahs.map { it.revelationPlace }.toSet())
    }

    @Test
    fun getSurahLooksUpByNumber() {
        val baqarah = getSurah(2)
        assertEquals("البقرة", baqarah?.nameArabic)
        assertEquals("Al-Baqarah", baqarah?.nameTransliterated)
        assertEquals("The Cow", baqarah?.nameEnglish)
        assertEquals(286, baqarah?.ayahCount)
        assertEquals("madinah", baqarah?.revelationPlace)
        assertNull(getSurah(0))
        assertNull(getSurah(115))
    }

    @Test
    fun searchSurahsReturnsAnArray() {
        assertEquals(listOf(2), searchSurahs("بقره").map { it.number })
        assertEquals(listOf(18), searchSurahs("cave").map { it.number })
        assertEquals(114, searchSurahs("").size)
        assertEquals(0, searchSurahs("zzzz").size)
    }

    @Test
    fun normalizeArabicFoldsText() {
        assertEquals("الاخلاص", normalizeArabic("الإِخْلَاص"))
    }

    @Test
    fun parseAyahKeyValidatesAndFormats() {
        val key = parseAyahKey("2:255")
        assertEquals(2, key?.surah)
        assertEquals(255, key?.ayah)
        assertEquals("2:255", key.toString())
        assertNull(parseAyahKey("2:287"))
        assertNull(parseAyahKey("nope"))
    }

    @Test
    fun tafsirSegmentsAreFlatExclusiveRanges() {
        val text = " قال الله لهم. إني أعلم"
        val ends = tafsirSegments(text)
        assertEquals(listOf(1, 14, 15, text.length), ends.toList())
        val keys = arrayOf(tafsirSegmentKey(text.substring(1, 14)), tafsirSegmentKey(text.substring(15)))
        assertEquals(1, resolveTafsirSegments(keys, 0, 1, tafsirSegmentKey("إني أعلم"), "", ""))
        assertNull(resolveTafsirSegments(keys, 0, 1, "غيره", "", ""))
    }
}
