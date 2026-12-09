package io.github.haithamassoli44.quran.ui.index

import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository.Companion.BLUE_ID
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository.Companion.GREEN_ID
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository.Companion.RED_ID
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository.Companion.YELLOW_ID
import io.github.haithamassoli44.quran.ui.testing.FakeMushafRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class IndexViewModelTest : MainDispatcherTest() {
    private val pages =
        mapOf(
            1 to (1..7).map { AyahKey(1, it) },
            7 to (38..48).map { AyahKey(2, it) },
            50 to (1..9).map { AyahKey(3, it) },
        )
    private val mushaf = FakeMushafRepository(pages = pages)
    private val bookmarks = FakeBookmarkRepository()

    private fun viewModel() = IndexViewModel(mushaf, bookmarks, logger)

    @Test
    fun listsTheIndexWithNothingCurrentUntilThePageIsKnown() =
        runTest {
            viewModel().state.test {
                val ready = assertIs<IndexUiState.Ready>(expectMostRecentItem())
                assertNull(ready.surahs.firstCurrentRow)
                assertEquals(5, ready.surahs.rows.count { it is IndexRow.SurahRow })
                assertEquals(6, ready.quarters.rows.count { it is IndexRow.QuarterRow })
            }
        }

    @Test
    fun marksTheSurahAndQuartersOfTheCurrentPage() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                viewModel.showPage(7)
                val ready = assertIs<IndexUiState.Ready>(expectMostRecentItem())
                assertEquals(listOf(2), ready.surahs.rows.currentNumbers())
                assertEquals(listOf(2, 3), ready.quarters.rows.currentNumbers())

                viewModel.showPage(50)
                val next = assertIs<IndexUiState.Ready>(expectMostRecentItem())
                assertEquals(listOf(3), next.surahs.rows.currentNumbers())
                assertEquals(listOf(9), next.quarters.rows.currentNumbers())
            }
        }

    @Test
    fun listsEveryBookmarkWithItsPage() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                val empty = assertIs<IndexUiState.Ready>(expectMostRecentItem()).bookmarks.orEmpty()
                assertEquals(listOf(RED_ID, YELLOW_ID, GREEN_ID, BLUE_ID), empty.map { it.id })
                assertTrue(empty.all { it.placed == null })

                bookmarks.place(BLUE_ID, AyahKey(2, 40))
                bookmarks.place(RED_ID, AyahKey(1, 1))

                val slots = assertIs<IndexUiState.Ready>(expectMostRecentItem()).bookmarks.orEmpty()
                assertEquals(
                    mapOf(RED_ID to (AyahKey(1, 1) to 1), BLUE_ID to (AyahKey(2, 40) to 7)),
                    slots.mapNotNull { slot -> slot.placed?.let { slot.id to (it.key to it.page) } }.toMap(),
                )
            }
        }

    @Test
    fun deletesABookmark() =
        runTest {
            bookmarks.place(GREEN_ID, AyahKey(3, 2))
            viewModel().deleteBookmark(GREEN_ID)

            assertEquals(listOf(RED_ID, YELLOW_ID, BLUE_ID), bookmarks.all.map { it.id })
        }

    @Test
    fun savesANewBookmarkOrAnEditedOne() =
        runTest {
            val viewModel = viewModel()
            viewModel.saveBookmark(null, "المراجعة", BookmarkColor.ORANGE)
            viewModel.saveBookmark(RED_ID, "الحفظ", BookmarkColor.PURPLE)

            assertEquals(
                listOf("الحفظ" to BookmarkColor.PURPLE, "المراجعة" to BookmarkColor.ORANGE),
                bookmarks.all.filter { it.name != null }.map { it.name to it.color },
            )
            assertEquals(5, bookmarks.all.size)
        }

    @Test
    fun aBrokenPackFailsTheIndex() =
        runTest {
            mushaf.failing = true
            viewModel().state.test {
                assertEquals(IndexUiState.Failed, expectMostRecentItem())
            }
        }

    private fun List<IndexRow>.currentNumbers(): List<Int> =
        mapNotNull { row ->
            when (row) {
                is IndexRow.SurahRow -> row.surah.number.takeIf { row.isCurrent }
                is IndexRow.QuarterRow -> row.quarter.number.takeIf { row.isCurrent }
                is IndexRow.JuzHeader -> null
            }
        }
}
