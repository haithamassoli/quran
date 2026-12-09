package io.github.haithamassoli44.quran.ui.study

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeStudyRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class AyahActionsViewModelTest : MainDispatcherTest() {
    private val ayah = AyahKey(2, 67)

    private fun viewModel(
        study: FakeStudyRepository =
            FakeStudyRepository(
                ayahs = mapOf(ayah to AyahStudy(ayah, TEXT, irab = null, nozool = null, tajweedNotes = null)),
                tafsirTexts = mapOf(ayah to mapOf(1 to "mokhtasar text", 3 to "saadi text")),
            ),
        bookmarks: FakeBookmarkRepository = FakeBookmarkRepository(),
    ) = AyahActionsViewModel(ayah, study, bookmarks, logger)

    @Test
    fun loadsTheTextAndTheFirstTafsir() =
        runTest {
            val state = viewModel().state.value

            assertEquals(ayah, state.ayah)
            assertEquals(TEXT, state.ayahText)
            assertEquals("mokhtasar text", state.tafsirPreview?.text)
            assertEquals(1, state.tafsirPreview?.book?.id)
        }

    @Test
    fun followsTheStoredStar() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = listOf(ayah))
            val viewModel = viewModel(bookmarks = bookmarks)

            assertTrue(viewModel.state.value.isStarred)

            bookmarks.remove(ayah)

            assertFalse(viewModel.state.value.isStarred)
        }

    @Test
    fun togglingTheStarAddsAndRemovesIt() =
        runTest {
            val bookmarks = FakeBookmarkRepository()
            val viewModel = viewModel(bookmarks = bookmarks)

            viewModel.toggleStar()
            assertEquals(listOf(ayah), bookmarks.keys)
            assertTrue(viewModel.state.value.isStarred)

            viewModel.toggleStar()
            assertEquals(emptyList(), bookmarks.keys)
            assertFalse(viewModel.state.value.isStarred)
        }

    @Test
    fun anUnreadablePackLeavesTheOptionalPartsEmpty() =
        runTest {
            val study = FakeStudyRepository(failure = IllegalStateException("pack missing"))
            val state = viewModel(study = study).state.value

            assertNull(state.ayahText)
            assertNull(state.tafsirPreview)
            assertFalse(state.isStarred)
        }

    private companion object {
        const val TEXT = "وَإِذۡ قَالَ مُوسَىٰ"
    }
}
