package io.github.haithamassoli44.quran.ui.surahdetail

import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SurahDetailViewModelTest : MainDispatcherTest() {
    private val repository = FakeBookmarkRepository()

    private fun viewModel(surahNumber: Int) = SurahDetailViewModel(surahNumber, repository, logger)

    @Test
    fun exposesTheSurah() {
        val surah = viewModel(18).surah

        assertEquals("Al-Kahf", surah?.nameTransliterated)
        assertEquals(110, surah?.ayahCount)
    }

    @Test
    fun toggleBookmarkPersistsABookmarkOnTheFirstAyah() =
        runTest {
            val viewModel = viewModel(18)

            viewModel.isBookmarked.test {
                assertFalse(awaitItem())

                viewModel.toggleBookmark()
                assertTrue(awaitItem())
                assertEquals(listOf(AyahKey(18, 1)), repository.keys)

                viewModel.toggleBookmark()
                assertFalse(awaitItem())
                assertEquals(emptyList(), repository.keys)
            }
        }

    @Test
    fun reflectsABookmarkThatExistsAlready() =
        runTest {
            repository.add(AyahKey(36, 1))

            viewModel(36).isBookmarked.test {
                assertTrue(expectMostRecentItem())
            }
        }

    @Test
    fun aBookmarkOnAnotherSurahDoesNotCount() =
        runTest {
            repository.add(AyahKey(36, 1))

            viewModel(37).isBookmarked.test {
                assertFalse(expectMostRecentItem())
            }
        }

    @Test
    fun anUnknownSurahHasNoDataAndIgnoresToggles() =
        runTest {
            val viewModel = viewModel(115)

            assertNull(viewModel.surah)
            viewModel.toggleBookmark()

            assertEquals(emptyList(), repository.keys)
            viewModel.isBookmarked.test {
                assertFalse(expectMostRecentItem())
            }
        }
}
