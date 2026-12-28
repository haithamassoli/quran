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
    fun tafsirSegmentsAreFlatExclusiveRanges() {
        val text = " قال الله لهم. إني أعلم"
        val ends = tafsirSegments(text)
        assertEquals(listOf(1, 14, 15, text.length), ends.toList())
        val keys = arrayOf(tafsirSegmentKey(text.substring(1, 14)), tafsirSegmentKey(text.substring(15)))
        assertEquals(1, resolveTafsirSegments(keys, 0, 1, tafsirSegmentKey("إني أعلم"), "", ""))
        assertNull(resolveTafsirSegments(keys, 0, 1, "غيره", "", ""))
    }

    @Test
    fun anExcerptHasAStartForEveryAyahHeard() {
        for (excerpt in excerpts()) {
            assertEquals(excerpt.ayahs.size, excerpt.starts.size, excerpt.id)
            assertEquals(excerpt.first, excerpt.ayahs.min(), excerpt.id)
            assertEquals(excerpt.last, excerpt.ayahs.max(), excerpt.id)
        }
    }

    @Test
    fun aVoiceHasNoAddressForASurahItDidNotRecord() {
        val talib = recitations().single { it.id == "saleh-talib" }
        assertEquals(1, talib.surahs.first())
        assertNull(surahAudioUrl(talib.id, 2))
        assertNull(surahTimingUrl(talib.id, 2))
        assertEquals("https://cdn.mp3quran.net/audio/saleh-talib/r1/025.mp3", surahAudioUrl(talib.id, 25))
    }
}
