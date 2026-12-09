package io.github.haithamassoli44.quran.ui.index

import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeMushafRepository
import io.github.haithamassoli44.quran.ui.testing.FakeStudyRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import io.github.haithamassoli44.quran.ui.testing.TestIndex
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

internal class IndexViewModelTest : MainDispatcherTest() {
    private val pages =
        mapOf(
            1 to (1..7).map { AyahKey(1, it) },
            7 to (38..48).map { AyahKey(2, it) },
            50 to (1..9).map { AyahKey(3, it) },
        )
    private val mushaf = FakeMushafRepository(pages = pages)
    private val bookmarks = FakeBookmarkRepository()

    private fun viewModel(study: FakeStudyRepository = FakeStudyRepository()) =
        IndexViewModel(mushaf, bookmarks, study, logger)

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
    fun listsStarredAyahsWithTheirPageAndText() =
        runTest {
            val key = AyahKey(2, 40)
            val text = "يَٰبَنِيٓ إِسۡرَٰٓءِيلَ"
            val study = AyahStudy(key, text, irab = null, nozool = null, tajweedNotes = null)
            val viewModel = viewModel(FakeStudyRepository(ayahs = mapOf(key to study)))
            viewModel.state.test {
                assertEquals(emptyList(), assertIs<IndexUiState.Ready>(expectMostRecentItem()).starred)

                bookmarks.add(key)
                bookmarks.add(AyahKey(1, 1))

                val starred = assertIs<IndexUiState.Ready>(expectMostRecentItem()).starred.orEmpty()
                assertEquals(
                    listOf(
                        StarredAyah(AyahKey(1, 1), mushafSurah(1), page = 1, text = null),
                        StarredAyah(key, mushafSurah(2), page = 7, text = text),
                    ),
                    starred,
                )
            }
        }

    @Test
    fun aBrokenPackFailsTheIndex() =
        runTest {
            mushaf.failing = true
            viewModel().state.test {
                assertEquals(IndexUiState.Failed, expectMostRecentItem())
            }
        }

    private fun mushafSurah(number: Int) = TestIndex.surahs.single { it.number == number }

    private fun List<IndexRow>.currentNumbers(): List<Int> =
        mapNotNull { row ->
            when (row) {
                is IndexRow.SurahRow -> row.surah.number.takeIf { row.isCurrent }
                is IndexRow.QuarterRow -> row.quarter.number.takeIf { row.isCurrent }
                is IndexRow.JuzHeader -> null
            }
        }
}
