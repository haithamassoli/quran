package com.haithamassoli.aywabayan.ui.search

import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSearchRepository
import com.haithamassoli.aywabayan.ui.testing.FakeTafsirSearchRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
internal class SearchViewModelTest : MainDispatcherTest() {
    private val search = FakeSearchRepository()
    private val mushaf = FakeMushafRepository()

    private fun TestScope.viewModel() =
        SearchViewModel(
            search,
            mushaf,
            FakeTafsirSearchRepository(),
            logger,
            searchDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

    /** The place the query named, or the one hit of the one group. */
    private fun SearchUiState.onlyHit(): SearchHit {
        val results = assertIs<SearchUiState.Results>(this)
        return results.place ?: results.sections
            .single()
            .hits
            .single()
    }

    /** Types [query] and waits out the typing pause. */
    private fun TestScope.type(
        viewModel: SearchViewModel,
        query: String,
    ) {
        viewModel.onQueryChange(query)
        advanceTimeBy(TYPING_PAUSE)
    }

    @Test
    fun showsNothingUntilSomethingIsTyped() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                assertEquals(SearchUiState.Idle, awaitItem())
                type(viewModel, "   ")
                expectNoEvents()
            }
            assertEquals(0, search.reads)
        }

    @Test
    fun findsAyahsByTheirTextOnceTypingPauses() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                viewModel.onQueryChange("ر")
                type(viewModel, "رحمه")
                // With an immediate repository the text is already indexed during the typing pause.
                val results = assertIs<SearchUiState.Results>(awaitItem())

                val ayahs = results.sections.single()
                assertEquals(SearchSectionKind.AYAHS, ayahs.kind)
                val hit = assertIs<SearchHit.Ayah>(ayahs.hits.single())
                assertEquals(AyahKey(2, 157), hit.ayah.key)
                assertEquals(24, hit.page)
                // The first letter alone was never searched: typing had not paused.
                expectNoEvents()
            }
        }

    @Test
    fun aNumberFindsThePageSurahJuzAndTheQuartersOfItsHizb() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "٢")
                val sections = assertIs<SearchUiState.Results>(expectMostRecentItem()).sections

                assertEquals(
                    listOf(
                        SearchSectionKind.PAGES,
                        SearchSectionKind.SURAHS,
                        SearchSectionKind.JUZ,
                        SearchSectionKind.QUARTERS,
                    ),
                    sections.map { it.kind },
                )
                assertEquals(SearchHit.Page(2, listOf("البقرة")), sections[0].hits.single())
                assertEquals(2, assertIs<SearchHit.Surah>(sections[1].hits.single()).page)
                // Juz 2 opens with 2:142, shown with its text.
                val juz = assertIs<SearchHit.Juz>(sections[2].hits.single())
                assertEquals(22, juz.page)
                assertEquals("«سيقول السفهاء من الناس»", juz.text)
                assertEquals(listOf(juz.juz.start), search.lookups)
                assertEquals(0, search.reads)
                // The test index has one quarter of hizb 2.
                assertEquals(listOf(11), sections[3].hits.map { it.page })
            }
        }

    @Test
    fun aPageSharedBySurahsNamesThemAll() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "106")
                val page =
                    assertIs<SearchUiState.Results>(expectMostRecentItem())
                        .sections
                        .first()
                        .hits
                        .first()

                assertEquals(SearchHit.Page(106, listOf("النساء", "المائدة")), page)
            }
        }

    @Test
    fun anAyahReferenceFindsThatAyah() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "2:255")
                val hit = expectMostRecentItem().onlyHit()

                assertEquals(42, assertIs<SearchHit.Ayah>(hit).page)
                assertEquals(listOf(AyahKey(2, 255)), search.lookups)
                assertEquals(0, search.reads)
            }
        }

    @Test
    fun typingPageNumbersAndReferencesDoesNotBuildTheTextIndex() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "٣٠٠")
                assertEquals(300, awaitItem().onlyHit().page)
                type(viewModel, "Baqara")
                val latin = assertIs<SearchUiState.Results>(awaitItem())
                assertEquals(SearchSectionKind.SURAHS, latin.sections.single().kind)
                type(viewModel, "۲:")
                assertEquals(SearchUiState.Results(emptyList()), awaitItem())
                assertEquals(emptyList(), search.lookups)

                type(viewModel, "۲:۲۵۵")
                assertEquals(42, awaitItem().onlyHit().page)
                assertEquals(listOf(AyahKey(2, 255)), search.lookups)
                assertEquals(0, search.reads)
            }
        }

    @Test
    fun pageLookupDoesNotWaitForTextAndReusesItOnceReady() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            search.gate = gate
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "الله")
                assertEquals(SearchUiState.Loading, awaitItem())
                type(viewModel, "300")
                assertEquals(300, awaitItem().onlyHit().page)
                gate.complete(Unit)
                expectNoEvents()
                type(viewModel, "٢")
                assertIs<SearchUiState.Results>(awaitItem())
            }
            assertEquals(1, search.reads)
            // Juz 2 is described from the text that was read.
            assertEquals(emptyList(), search.lookups)
        }

    @Test
    fun aFailedReferenceDoesNotPoisonTheNextLookup() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                search.failing = true
                type(viewModel, "2:157")
                assertEquals(SearchUiState.Failed, awaitItem())

                search.failing = false
                type(viewModel, "2:255")
                assertEquals(42, awaitItem().onlyHit().page)
            }
            assertEquals(0, search.reads)
        }

    @Test
    fun aQueryThatFindsNothingGivesNoSections() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "كهيعص")
                assertEquals(SearchUiState.Results(emptyList()), expectMostRecentItem())
            }
        }

    @Test
    fun saysItIsLoadingWhileTheTextIsReadAndReadsItOnce() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            search.gate = gate
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "الله")
                assertEquals(SearchUiState.Loading, awaitItem())

                gate.complete(Unit)
                assertIs<SearchUiState.Results>(awaitItem())

                // Read once: the next query shows no loading state.
                type(viewModel, "سيقول")
                assertIs<SearchUiState.Results>(awaitItem())
            }
            assertEquals(1, search.reads)
        }

    @Test
    fun saysWhenTheTextCannotBeRead() =
        runTest {
            search.failing = true
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "الله")
                assertEquals(SearchUiState.Failed, expectMostRecentItem())
            }
        }

    @Test
    fun triesAgainAfterAFailedRead() =
        runTest {
            search.failing = true
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                type(viewModel, "الله")
                assertEquals(SearchUiState.Failed, expectMostRecentItem())

                search.failing = false
                type(viewModel, "الحي")
                assertIs<SearchUiState.Results>(expectMostRecentItem())
            }
            assertEquals(2, search.reads)
        }

    @Test
    fun aPlaceInWordsIsFoundAloneWithoutTheTextOrTheTafsirs() =
        runTest {
            val viewModel = viewModel()
            viewModel.state.test {
                skipItems(1)
                viewModel.tafsirs.state.test {
                    assertEquals(TafsirSearchUiState.Idle, awaitItem())
                    type(viewModel, "البقرة ٢٥٥")
                    expectNoEvents()
                }
                assertEquals(AyahKey(2, 255), assertIs<SearchHit.Ayah>(expectMostRecentItem().onlyHit()).ayah.key)
                type(viewModel, "الجزء ٢")
                assertEquals("«سيقول السفهاء من الناس»", assertIs<SearchHit.Juz>(awaitItem().onlyHit()).text)
                type(viewModel, "حزب ١")
                assertEquals(1, assertIs<SearchHit.Quarter>(awaitItem().onlyHit()).quarter.number)
                assertEquals(0, search.reads)
            }
        }

    @Test
    fun theSearchKeyOpensThePlaceAtOnce() =
        runTest {
            val viewModel = viewModel()
            // Before the typing pause and before any result: the place comes from the query itself.
            val pages = mapOf("٥٠" to 50, "صفحة ٦" to 6, "البقرة ٢٥٥" to 42, "جزء ٣" to 42, "حزب ٢" to 11)
            for ((query, page) in pages) {
                viewModel.onQueryChange(query)
                assertEquals(page, viewModel.submitted()?.page, query)
            }
            // Pointed out on its page.
            viewModel.onQueryChange("٢:٢٥٥")
            assertIs<SearchHit.Ayah>(viewModel.submitted())

            viewModel.onQueryChange("رحمة")
            assertEquals(null, viewModel.submitted())
        }

    private companion object {
        val TYPING_PAUSE = 200.milliseconds
    }
}
