package io.github.haithamassoli44.quran.ui.study

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.GREEN
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.RED
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.YELLOW
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeMushafRepository
import io.github.haithamassoli44.quran.ui.testing.FakeStudyRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class AyahActionsViewModelTest : MainDispatcherTest() {
    private val ayah = AyahKey(2, 67)
    private val mushaf =
        FakeMushafRepository(
            pages =
                mapOf(
                    1 to listOf(AyahKey(1, 1)),
                    10 to listOf(ayah, AyahKey(2, 66)),
                ),
        )

    private fun viewModel(
        study: FakeStudyRepository =
            FakeStudyRepository(
                ayahs = mapOf(ayah to AyahStudy(ayah, TEXT, irab = null, nozool = null, tajweedNotes = null)),
                tafsirTexts = mapOf(ayah to mapOf(1 to "mokhtasar text", 3 to "saadi text")),
            ),
        bookmarks: FakeBookmarkRepository = FakeBookmarkRepository(),
    ) = AyahActionsViewModel(ayah, study, mushaf, bookmarks, logger)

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
    fun listsEveryColourWithTheAyahAndPageItMarks() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(YELLOW to AyahKey(2, 66)))
            val slots =
                viewModel(bookmarks = bookmarks)
                    .state.value.bookmarks
                    .orEmpty()

            assertEquals(BookmarkColor.entries, slots.map { it.color })
            val yellow = slots.single { it.color == YELLOW }.placed
            assertEquals(AyahKey(2, 66), yellow?.key)
            assertEquals(10, yellow?.page)
            assertEquals(listOf(YELLOW), slots.filter { it.placed != null }.map { it.color })
        }

    @Test
    fun tappingAColourPlacesItHereThenReportsDone() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(GREEN to AyahKey(1, 1)))
            val viewModel = viewModel(bookmarks = bookmarks)
            var done = 0

            viewModel.toggleBookmark(GREEN) { done++ }

            assertEquals(mapOf(GREEN to ayah), bookmarks.placed)
            assertEquals(1, done)
        }

    @Test
    fun tappingTheColourThatMarksThisAyahRemovesIt() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(RED to ayah, YELLOW to ayah))
            val viewModel = viewModel(bookmarks = bookmarks)

            viewModel.toggleBookmark(RED) {}

            assertEquals(mapOf(YELLOW to ayah), bookmarks.placed)
        }

    @Test
    fun aFailedWriteStillReportsDone() =
        runTest {
            val bookmarks = FakeBookmarkRepository().apply { failing = true }
            var done = false

            viewModel(bookmarks = bookmarks).toggleBookmark(RED) { done = true }

            assertEquals(emptyMap(), bookmarks.placed)
            assertEquals(true, done)
        }

    @Test
    fun anUnreadablePackLeavesTheOptionalPartsEmpty() =
        runTest {
            val study = FakeStudyRepository(failure = IllegalStateException("pack missing"))
            val state = viewModel(study = study).state.value

            assertNull(state.ayahText)
            assertNull(state.tafsirPreview)
        }

    private companion object {
        const val TEXT = "وَإِذۡ قَالَ مُوسَىٰ"
    }
}
