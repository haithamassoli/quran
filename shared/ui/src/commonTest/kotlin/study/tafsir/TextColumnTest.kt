package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.study.PrintedAyah
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rows of the vertical text mushaf, and where it opens in them. */
@OptIn(ExperimentalCoroutinesApi::class)
class TextColumnTest {
    private val ayahs =
        listOf(
            PrintedAyah(AyahKey(1, 1), 1, "بسم الله"),
            PrintedAyah(AyahKey(1, 2), 1, "الحمد لله"),
            PrintedAyah(AyahKey(2, 1), 2, "الم"),
            PrintedAyah(AyahKey(2, 2), 2, "ذلك"),
            PrintedAyah(AyahKey(2, 3), 3, "الذين"),
            // Two surahs on one page; at-Tawbah has no basmala.
            PrintedAyah(AyahKey(9, 1), 3, "براءة"),
        )
    private val rows = ColumnRows(ayahs)

    @Test
    fun everyPageOpensWithItsNumberAndEverySurahWithItsName() {
        assertEquals(
            listOf(
                "page:1",
                "surah:1",
                "ayah:1:1",
                "ayah:1:2",
                "page:2",
                "surah:2",
                "basmala:2",
                "ayah:2:1",
                "ayah:2:2",
                "page:3",
                "ayah:2:3",
                "surah:9",
                "ayah:9:1",
            ),
            rows.rows.map { it.key },
        )
        assertEquals("بسم الله", (rows.rows[6] as TafsirRow.Basmala).text)
    }

    @Test
    fun rowsPagesAndAyahsAreFoundFromEachOther() {
        assertEquals(listOf(0, 4, 9), (1..3).map(rows::firstRow))
        assertEquals(listOf(1, 1, 2, 2, 3, 3), listOf(0, 3, 4, 8, 9, 12).map(rows::pageOf))
        assertEquals(10, rows.rowOf(AyahKey(2, 3)))
        assertNull(rows.rowOf(AyahKey(114, 6)))
        assertEquals("بسم الله".length + "الحمد لله".length, rows.pageLength(1))
        assertEquals(0, rows.length(4))
    }

    @Test
    fun theColumnOpensAtThePageOrExactlyWhereItWasLeft() {
        val atPage = TextColumn(ColumnPlace(page = 2)).also { it.show(rows) }
        assertEquals(4, assertNotNull(atPage.list).firstVisibleItemIndex)
        val left = TextColumn(ColumnPlace(page = 2, row = 3, offset = 40)).also { it.show(rows) }
        assertEquals(3, assertNotNull(left.list).firstVisibleItemIndex)
        assertEquals(40, assertNotNull(left.list).firstVisibleItemScrollOffset)
        assertEquals(2, left.currentPage)
    }

    @Test
    fun aJumpBeforeTheTextIsReadIsWhereItOpens() =
        runTest {
            val column = TextColumn(ColumnPlace(page = 1, row = 2, offset = 40))
            column.jump(3, AyahKey(9, 1))
            assertEquals(3, column.currentPage)
            assertTrue(column.shows(3))
            assertFalse(column.shows(1))
            column.show(rows)
            assertEquals(12, assertNotNull(column.list).firstVisibleItemIndex)
            assertEquals(0, assertNotNull(column.list).firstVisibleItemScrollOffset)
        }

    @Test
    fun anAyahPointedAtBesideTheTextOpensAtItsPage() =
        runTest {
            val column = TextColumn(ColumnPlace(page = 1)).also { it.show(rows) }
            // Without a screen the scroll waits for the list's first layout.
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { column.reveal(AyahKey(2, 3)) }
            assertEquals(3, column.currentPage)
        }
}
