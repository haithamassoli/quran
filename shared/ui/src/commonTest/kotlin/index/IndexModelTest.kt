package com.haithamassoli.aywabayan.ui.index

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.testing.TestIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class IndexModelTest {
    private val data = MushafIndexData(TestIndex.surahs, TestIndex.juzs, TestIndex.quarters)

    @Test
    fun surahsAreGroupedUnderTheJuzTheyStartIn() {
        val rows = surahIndex(data, span = null).rows

        // As in the Ayah app: the second juz lies inside al-Baqarah, so its header has no rows.
        assertEquals(
            listOf(
                "juz-1",
                "surah-1",
                "surah-2",
                "juz-2",
                "juz-3",
                "surah-3",
                "juz-4",
                "surah-4",
                "juz-5",
                "surah-5",
            ),
            rows.map {
                it.key
            },
        )
    }

    @Test
    fun withoutAPageNoRowIsCurrent() {
        assertNull(surahIndex(data, span = null).firstCurrentRow)
        assertNull(quarterIndex(data, span = null).firstCurrentRow)
    }

    @Test
    fun theSurahOfThePageIsCurrent() {
        val list = surahIndex(data, PageSpan(AyahKey(2, 6), AyahKey(2, 16)))

        assertEquals(listOf(2), list.currentSurahs())
        assertEquals(2, list.firstCurrentRow)
    }

    @Test
    fun everySurahPrintedOnThePageIsCurrent() {
        // Page 106 ends an-Nisa' and starts al-Ma'idah.
        val list = surahIndex(data, PageSpan(AyahKey(4, 171), AyahKey(5, 2)))

        assertEquals(listOf(4, 5), list.currentSurahs())
        assertEquals(list.rows.indexOfFirst { it.key == "surah-4" }, list.firstCurrentRow)
    }

    @Test
    fun quartersAreGroupedUnderTheirJuz() {
        val rows = quarterIndex(data, span = null).rows

        assertEquals(
            listOf(
                "juz-1",
                "quarter-1",
                "quarter-2",
                "quarter-3",
                "quarter-4",
                "quarter-5",
                "juz-2",
                "quarter-9",
                "juz-3",
                "juz-4",
                "juz-5",
            ),
            rows.map { it.key },
        )
        val third = rows.filterIsInstance<IndexRow.QuarterRow>().single { it.quarter.number == 3 }
        assertEquals(2, third.surah.number)
    }

    @Test
    fun aQuarterStartingHalfwayDownThePageSharesItWithThePreviousOne() {
        // Page 7: the third quarter starts at 2:44, below the end of the second.
        val list = quarterIndex(data, PageSpan(AyahKey(2, 38), AyahKey(2, 48)))

        assertEquals(listOf(2, 3), list.currentQuarters())
    }

    @Test
    fun aQuarterStartingAtTheTopOfThePageIsTheOnlyCurrentOne() {
        val list = quarterIndex(data, PageSpan(AyahKey(2, 60), AyahKey(2, 69)))

        assertEquals(listOf(4), list.currentQuarters())
    }

    @Test
    fun theLastQuarterRunsToTheEndOfTheMushaf() {
        val list = quarterIndex(data, PageSpan(AyahKey(3, 1), AyahKey(3, 9)))

        assertEquals(listOf(9), list.currentQuarters())
    }

    @Test
    fun aPageSpanCannotRunBackwards() {
        assertFailsWith<IllegalArgumentException> { PageSpan(AyahKey(2, 10), AyahKey(2, 9)) }
    }

    @Test
    fun theRubElHizbSignIsDroppedFromQuarterTexts() {
        assertEquals("إِنَّ ٱللَّهَ", " إِنَّ ٱللَّهَ".withoutQuranMarks())
        assertEquals("إِنَّ ٱللَّهَ", "إِنَّ ٱللَّهَ".withoutQuranMarks())
    }

    private fun IndexList.currentSurahs(): List<Int> =
        rows.filterIsInstance<IndexRow.SurahRow>().filter { it.isCurrent }.map { it.surah.number }

    private fun IndexList.currentQuarters(): List<Int> =
        rows.filterIsInstance<IndexRow.QuarterRow>().filter { it.isCurrent }.map { it.quarter.number }
}
