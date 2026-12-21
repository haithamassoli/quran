package com.haithamassoli.aywabayan.ui.reader.rendering

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.RevelationPlace
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.ui.testing.TestIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class PageGuideTest {
    /** The start of the real index plus the end of juz 30, where pages hold up to three surahs. */
    private val guide =
        PageGuide(
            surahs = TestIndex.surahs + juzAmmaEnd.shuffled(),
            juzs = TestIndex.juzs.reversed() + JuzEntry(30, "الجزء الثلاثون", AyahKey(78, 1), startPage = 582),
        )

    private fun PageGuide.surahNumbersOn(page: Int) = surahsOn(page).map { it.number }

    @Test
    fun aPageInsideASurahHoldsOnlyThatSurah() {
        assertEquals(listOf(1), guide.surahNumbersOn(1))
        assertEquals(listOf(2), guide.surahNumbersOn(30))
    }

    @Test
    fun aPageWhereASurahEndsAndAnotherStartsHoldsBoth() {
        // Page 106 holds the last ayah of An-Nisa and the start of Al-Ma'idah.
        assertEquals(listOf(4, 5), guide.surahNumbersOn(106))
    }

    @Test
    fun aPageCanHoldThreeSurahsInMushafOrder() {
        assertEquals(listOf(109, 110, 111), guide.surahNumbersOn(603))
        assertEquals(listOf(112, 113, 114), guide.surahNumbersOn(604))
    }

    @Test
    fun theJuzIsTheLastOneStartingOnOrBeforeThePage() {
        assertEquals(1, guide.juzOf(1))
        assertEquals(1, guide.juzOf(21))
        assertEquals(2, guide.juzOf(22))
        assertEquals(5, guide.juzOf(106))
        assertEquals(30, guide.juzOf(604))
    }

    @Test
    fun anEmptyIndexKnowsNothing() {
        val empty = PageGuide(emptyList(), emptyList())
        assertEquals(emptyList(), empty.surahsOn(50))
        assertNull(empty.juzOf(50))
        assertFalse(empty.crossesSurah(49, 50))
    }

    @Test
    fun crossingIntoAnotherSurahIsFeltOnceEachWay() {
        // Forwards: page 49 is the last of Al-Baqarah, page 50 opens Al Imran.
        assertFalse(guide.crossesSurah(48, 49))
        assertTrue(guide.crossesSurah(49, 50))
        assertFalse(guide.crossesSurah(50, 51))
        // Backwards over a shared page (106 holds An-Nisa and Al-Ma'idah): one tick, leaving Al-Ma'idah.
        assertFalse(guide.crossesSurah(107, 106))
        assertTrue(guide.crossesSurah(106, 105))
        // A fast drag that skips pages still notices.
        assertTrue(guide.crossesSurah(10, 60))
        assertFalse(guide.crossesSurah(10, 10))
    }

    @Test
    fun theSurahBeforeIsTheStartOfThisSurahUntilItsFirstPage() {
        // Inside Al-Baqarah (pages 2 to 49) it goes back to its start; from its first page, to Al-Fatiha.
        assertEquals(2, guide.surahBefore(30)?.number)
        assertEquals(1, guide.surahBefore(2)?.number)
        // Page 106 opens Al-Ma'idah below the end of An-Nisa: An-Nisa is the one before.
        assertEquals(4, guide.surahBefore(106)?.number)
        assertNull(guide.surahBefore(1))
    }

    @Test
    fun theSurahAfterStartsOnALaterPage() {
        assertEquals(3, guide.surahAfter(30)?.number)
        // Al-Ma'idah starts on page 106 itself, so from there the next surah is further on.
        assertEquals(5, guide.surahAfter(105)?.number)
        // From page 603 the next page holds three surahs; the first of them is the one to open.
        assertEquals(112, guide.surahAfter(603)?.number)
        assertNull(guide.surahAfter(604))
    }

    private companion object {
        val juzAmmaEnd =
            listOf(
                surah(109, "الكافرون", 603),
                surah(110, "النصر", 603),
                surah(111, "المسد", 603),
                surah(112, "الإخلاص", 604),
                surah(113, "الفلق", 604),
                surah(114, "الناس", 604),
            )

        fun surah(
            number: Int,
            name: String,
            page: Int,
        ) = SurahEntry(number, name, "Surah $number", 5, RevelationPlace.MAKKAH, page, page, 0xE000 + number)
    }
}
