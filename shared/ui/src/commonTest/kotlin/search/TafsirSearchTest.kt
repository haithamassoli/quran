package com.haithamassoli.aywabayan.ui.search

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.data.tafsirsearch.IndexState
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSearchRepository
import com.haithamassoli.aywabayan.ui.testing.FakeTafsirSearchRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The tafsirs' part of the search ([TafsirSearch]) through [SearchViewModel], over the real ranking. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class TafsirSearchTest : MainDispatcherTest() {
    private val saadi = TafsirBook(3, "saadi", "تفسير السعدي", "السعدي")
    private val katheer = TafsirBook(5, "katheer", "تفسير ابن كثير", "ابن كثير")
    private val riba = AyahKey(2, 275)

    private val repository =
        FakeTafsirSearchRepository(
            texts =
                mapOf(
                    saadi to mapOf(riba to "حرم الله الربا لما فيه من الظلم", AyahKey(3, 130) to "نهى عن أكل الربا"),
                    katheer to
                        mapOf(riba to "آكل الربا يقوم من قبره") +
                        (1..MANY).associate { AyahKey(4, 2 * it) to "ذكر الميراث في الموضع $it" },
                ),
            dictionary = "فوائد البنوك = الربا",
            topics = listOf("1", "", "الصبر", "2:157,2:153").joinToString("\t"),
        )

    private fun TestScope.viewModel() =
        SearchViewModel(
            FakeSearchRepository(),
            FakeMushafRepository(),
            repository,
            logger,
            searchDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

    private fun TestScope.type(
        viewModel: SearchViewModel,
        query: String,
    ) {
        viewModel.onQueryChange(query)
        advanceTimeBy(200.milliseconds)
    }

    private fun ReceiveTurbine<TafsirSearchUiState>.found() =
        assertIs<TafsirSearchUiState.Found>(expectMostRecentItem())

    /** On Android the app opens before its own books are in place: until then «لم نجد» would be untrue. */
    @Test
    fun booksStillCopiedAreNotSaidToHoldNothing() {
        val asked = TafsirSearchUiState.Asked("الربا", TafsirFilters(), widened = true)
        val nothing = TafsirSearchUiState.Found(asked, emptyList(), emptyList(), 0, 0, emptyList(), suggestion = null)

        fun found(booksInPlace: Boolean) =
            TafsirsFound(nothing, SearchedBooks(), TafsirFilters(), emptyList(), booksInPlace)

        assertTrue(found(booksInPlace = true).addNothing)
        assertFalse(found(booksInPlace = false).addNothing)
    }

    @Test
    fun onlyWordsAreSearchedInTheTafsirs() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "٢٥٥")
                type(viewModel, "baqarah")
                assertEquals(TafsirSearchUiState.Idle, expectMostRecentItem())
            }
        }

    @Test
    fun aQuestionOfTodayIsWidenedUntilTheReaderWantsTheirOwnWords() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "فوائد البنوك ")
                val widened = found()
                assertEquals(listOf("الربا"), widened.alsoSearched)
                assertEquals(setOf(riba, AyahKey(3, 130)), widened.matches.map { it.ayah }.toSet())
                assertEquals(1, widened.matches.single { it.ayah == riba }.others)

                viewModel.tafsirs.onWiden(widened.asked.query, false)
                val own = found()
                assertEquals(false, own.asked.widened)
                assertEquals(emptyList(), own.matches)

                // Another question is widened again.
                type(viewModel, "ما حكم فوائد البنوك")
                assertEquals(listOf("الربا"), found().alsoSearched)
            }
        }

    @Test
    fun theFiltersKeepToTheBooksAndTheSurahChosen() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الربا")
                viewModel.tafsirs.onFilters(TafsirFilters(books = setOf("katheer")))
                assertEquals(listOf(riba to "katheer"), found().matches.map { it.ayah to it.book.slug })
                viewModel.tafsirs.onFilters(TafsirFilters(surah = 3))
                assertEquals(listOf(AyahKey(3, 130)), found().matches.map { it.ayah })
            }
        }

    @Test
    fun aBookThatBecomesReadyIsSearchedAtOnce() =
        runTest {
            repository.setState("katheer", IndexState.Preparing(0.5f))
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الميراث")
                assertEquals(0, found().total)
                repository.setState("katheer", IndexState.Ready)
                assertEquals(MANY, found().total)
            }
        }

    @Test
    fun moreMatchesComeWhenTheListAsksForThem() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الميراث")
                val first = found()
                assertEquals(20, first.matches.size)
                viewModel.tafsirs.showMore(20)
                val all = found()
                assertEquals(MANY, all.matches.size)
                assertEquals(first.matches, all.matches.take(20))
            }
        }

    @Test
    fun theReaderBackFromATafsirFindsTheListAsLongAsTheyLeftIt() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الميراث")
                viewModel.tafsirs.showMore(20)
                assertEquals(MANY, found().matches.size)
            }
            advanceTimeBy(6.seconds)
            viewModel.tafsirs.state.test {
                // Another book was ready meanwhile, so it was searched again.
                repository.setState("saadi", IndexState.Preparing(0f))
                assertEquals(MANY, found().matches.size)
                type(viewModel, "ذكر الميراث")
                assertEquals(20, found().matches.size)
            }
        }

    @Test
    fun aDeletedBookIsNoLongerAFilter() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الربا")
                viewModel.tafsirs.onFilters(TafsirFilters(books = setOf("katheer")))
                assertEquals(1, found().total)
                repository.books.update { books -> books.filter { it.book.slug != "katheer" } }
                val found = found()
                assertEquals(emptySet(), found.asked.filters.books)
                assertEquals(2, found.total)
            }
        }

    @Test
    fun aTopicBringsItsAyahsWithTheirPages() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الصبر")
                // The test mushaf has no 2:153.
                val topic = found().topics.single()
                assertEquals(listOf(AyahKey(2, 157) to 24), topic.ayahs.map { it.ayah.key to it.page })
            }
        }

    @Test
    fun aSlipIsRepairedAndSaidSo() =
        runTest {
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الميراث")
                assertNull(found().suggestion)
                type(viewModel, "الميراص")
                val found = found()
                assertEquals("الميراث", found.suggestion)
                assertEquals(MANY, found.total)
            }
        }

    @Test
    fun aFailedSearchSaysSoAndTheNextOneTriesAgain() =
        runTest {
            repository.failing = true
            val viewModel = viewModel()
            viewModel.tafsirs.state.test {
                type(viewModel, "الربا")
                assertEquals(TafsirSearchUiState.Failed, expectMostRecentItem())
                repository.failing = false
                type(viewModel, "الربا والظلم")
                assertTrue(found().matches.isNotEmpty())
            }
        }

    private companion object {
        const val MANY = 25
    }
}
