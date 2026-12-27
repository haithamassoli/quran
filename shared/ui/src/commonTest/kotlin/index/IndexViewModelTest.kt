package com.haithamassoli.aywabayan.ui.index

import androidx.lifecycle.viewModelScope
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.BLUE_ID
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.GREEN_ID
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.RED_ID
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.YELLOW_ID
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReadingHistoryRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.TestClock
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

internal class IndexViewModelTest : MainDispatcherTest() {
    private val pages =
        mapOf(
            1 to (1..7).map { AyahKey(1, it) },
            7 to (38..48).map { AyahKey(2, it) },
            8 to (49..57).map { AyahKey(2, it) },
            50 to (1..9).map { AyahKey(3, it) },
        )
    private val mushaf = FakeMushafRepository(pages = pages)
    private val bookmarks = FakeBookmarkRepository()
    private val clock = TestClock()
    private val history = FakeReadingHistoryRepository(clock)

    private fun viewModel() = IndexViewModel(mushaf, bookmarks, history, logger)

    /** Watches the states of a new view model, then waits for its lists, made on another thread, to stop. */
    private suspend fun watching(watch: suspend ReceiveTurbine<IndexUiState>.(IndexViewModel) -> Unit) {
        val viewModel = viewModel()
        viewModel.state.test {
            watch(viewModel)
            cancelAndIgnoreRemainingEvents()
        }
        viewModel.viewModelScope.coroutineContext.job
            .cancelAndJoin()
    }

    /** The next state that [holds]: the lists come when they are made, the rest of a state does not wait for them. */
    private suspend fun ReceiveTurbine<IndexUiState>.awaitState(holds: (IndexUiState) -> Boolean): IndexUiState {
        var state = awaitItem()
        while (!holds(state)) state = awaitItem()
        return state
    }

    private suspend fun ReceiveTurbine<IndexUiState>.awaitReady(
        holds: (IndexUiState.Ready) -> Boolean = { true },
    ): IndexUiState.Ready = assertIs(awaitState { it is IndexUiState.Ready && holds(it) })

    @Test
    fun listsTheIndexWithNothingCurrentUntilThePageIsKnown() =
        runTest {
            watching {
                val ready = awaitReady()
                assertNull(ready.surahs.firstCurrentRow)
                assertEquals(5, ready.surahs.rows.count { it is IndexRow.SurahRow })
                assertEquals(6, ready.quarters.rows.count { it is IndexRow.QuarterRow })
            }
        }

    @Test
    fun marksTheSurahAndQuartersOfTheCurrentPage() =
        runTest {
            watching { viewModel ->
                viewModel.showPage(7)
                val ready = awaitReady { it.surahs.firstCurrentRow != null }
                assertEquals(listOf(2), ready.surahs.rows.currentNumbers())
                assertEquals(listOf(2, 3), ready.quarters.rows.currentNumbers())

                viewModel.showPage(50)
                val next = awaitReady { it.surahs != ready.surahs }
                assertEquals(listOf(3), next.surahs.rows.currentNumbers())
                assertEquals(listOf(9), next.quarters.rows.currentNumbers())
            }
        }

    @Test
    fun anUnchangedListKeepsItsInstance() =
        runTest {
            watching { viewModel ->
                viewModel.showPage(7)
                val first = awaitReady { it.surahs.firstCurrentRow != null }

                // A bookmark changes the state but not the lists, nor does a page of the same surah change the
                // surah list: their rows keep the same instances and can skip recomposition.
                bookmarks.place(BLUE_ID, AyahKey(2, 40))
                val bookmarked = awaitReady { it.placed().isNotEmpty() }
                assertSame(first.surahs, bookmarked.surahs)
                assertSame(first.quarters, bookmarked.quarters)

                viewModel.showPage(8)
                val turned = awaitReady { it.quarters != first.quarters }
                assertSame(first.surahs, turned.surahs)
            }
        }

    @Test
    fun listsEveryBookmarkWithItsPage() =
        runTest {
            watching {
                val empty = awaitReady { it.bookmarks != null }.bookmarks.orEmpty()
                assertEquals(listOf(RED_ID, YELLOW_ID, GREEN_ID, BLUE_ID), empty.map { it.id })
                assertTrue(empty.all { it.placed == null })

                bookmarks.place(BLUE_ID, AyahKey(2, 40))
                bookmarks.place(RED_ID, AyahKey(1, 1))

                assertEquals(
                    mapOf(RED_ID to (AyahKey(1, 1) to 1), BLUE_ID to (AyahKey(2, 40) to 7)),
                    awaitReady { it.placed().size == 2 }.placed(),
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
    fun listsTheLastPlacesReadWithoutTheCurrentPage() =
        runTest {
            // Five places, read one minute apart; 50 twice, which lists it once.
            for (page in listOf(1, 50, 7, 300, 50)) {
                history.begin(page)
                clock.advanceBy(1.minutes)
            }
            val turned = history.begin(400).id
            history.moveTo(turned, 402)

            watching { viewModel ->
                viewModel.showPage(402)
                val recent = awaitReady { it.recent != null }.recent.orEmpty()
                assertEquals(listOf(50, 300, 7), recent.map { it.page })

                viewModel.showPage(5)
                val next = awaitReady { it.recent != recent }.recent.orEmpty()
                assertEquals(listOf(402, 50, 300), next.map { it.page })
                assertEquals(400, next.first().startPage)
            }
        }

    @Test
    fun listsNoPlaceReadUntilThePageIsKnown() =
        runTest {
            history.begin(7)
            watching { viewModel ->
                // The history is read before the bookmark is placed: states with the bookmark leave it out on purpose.
                bookmarks.place(BLUE_ID, AyahKey(2, 40))
                assertNull(awaitReady { it.placed().isNotEmpty() }.recent)

                viewModel.showPage(50)
                assertEquals(listOf(7), awaitReady { it.recent != null }.recent?.map { it.page })
            }
        }

    @Test
    fun aHistoryThatCannotBeReadListsNothing() =
        runTest {
            history.failing = true
            watching { viewModel ->
                viewModel.showPage(7)
                val ready = awaitReady { it.recent != null && it.bookmarks != null }
                assertEquals(emptyList(), ready.recent)
                assertEquals(4, ready.bookmarks?.size)
            }
        }

    @Test
    fun deletesAPlaceRead() =
        runTest {
            val id = history.begin(7).id
            history.begin(50)
            viewModel().deleteRecent(id)

            assertEquals(listOf(50), history.all.map { it.page })
        }

    @Test
    fun aBrokenPackFailsTheIndex() =
        runTest {
            mushaf.failing = true
            watching { assertEquals(IndexUiState.Failed, awaitState { it != IndexUiState.Loading }) }
        }

    /** The ayah and the page of each bookmark that marks one. */
    private fun IndexUiState.Ready.placed(): Map<Long, Pair<AyahKey, Int?>> =
        bookmarks.orEmpty().mapNotNull { slot -> slot.placed?.let { slot.id to (it.key to it.page) } }.toMap()

    private fun List<IndexRow>.currentNumbers(): List<Int> =
        mapNotNull { row ->
            when (row) {
                is IndexRow.SurahRow -> row.surah.number.takeIf { row.isCurrent }
                is IndexRow.QuarterRow -> row.quarter.number.takeIf { row.isCurrent }
                is IndexRow.JuzHeader -> null
            }
        }
}
