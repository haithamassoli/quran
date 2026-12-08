package io.github.haithamassoli44.quran.ui.surahlist

import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.Surahs
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SurahListViewModelTest : MainDispatcherTest() {
    @Test
    fun startsWithEverySurahAndAnEmptyQuery() {
        val viewModel = SurahListViewModel(FakeBookmarkRepository())

        assertEquals("", viewModel.query)
        assertEquals(Surahs.all, viewModel.surahs)
    }

    @Test
    fun typingFiltersTheSurahs() {
        val viewModel = SurahListViewModel(FakeBookmarkRepository())

        viewModel.onQueryChange("cave")
        assertEquals("cave", viewModel.query)
        assertEquals(listOf(18), viewModel.surahs.map { it.number })

        viewModel.onQueryChange("البقره")
        assertEquals(listOf(2), viewModel.surahs.map { it.number })

        viewModel.onQueryChange("36")
        assertEquals(listOf(36), viewModel.surahs.map { it.number })
    }

    @Test
    fun aQueryWithoutMatchesGivesAnEmptyList() {
        val viewModel = SurahListViewModel(FakeBookmarkRepository())

        viewModel.onQueryChange("zzzz")

        assertEquals(emptyList(), viewModel.surahs)
    }

    @Test
    fun clearingTheQueryShowsEverySurahAgain() {
        val viewModel = SurahListViewModel(FakeBookmarkRepository())

        viewModel.onQueryChange("cave")
        viewModel.onQueryChange("")

        assertEquals(Surahs.all, viewModel.surahs)
    }

    @Test
    fun bookmarkedSurahsFollowTheRepository() =
        runTest {
            val repository = FakeBookmarkRepository(initial = listOf(AyahKey(2, 255), AyahKey(2, 1)))
            val viewModel = SurahListViewModel(repository)

            viewModel.bookmarkedSurahs.test {
                assertEquals(setOf(2), expectMostRecentItem())
                repository.add(AyahKey(18, 1))
                assertEquals(setOf(2, 18), awaitItem())
                repository.remove(AyahKey(2, 255))
                expectNoEvents()
                repository.remove(AyahKey(2, 1))
                assertEquals(setOf(18), awaitItem())
            }
        }
}
