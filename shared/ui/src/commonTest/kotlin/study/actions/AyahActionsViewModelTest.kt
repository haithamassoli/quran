package io.github.haithamassoli44.quran.ui.study.actions

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.BLUE
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.GREEN
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.PURPLE
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.RED
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.YELLOW
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository.Companion.GREEN_ID
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository.Companion.RED_ID
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository.Companion.YELLOW_ID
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
    fun listsEveryBookmarkWithTheAyahAndPageItMarks() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(YELLOW_ID to AyahKey(2, 66)))
            val slots =
                viewModel(bookmarks = bookmarks)
                    .state.value.bookmarks
                    .orEmpty()

            assertEquals(listOf(RED, YELLOW, GREEN, BLUE), slots.map { it.color })
            val yellow = slots.single { it.id == YELLOW_ID }.placed
            assertEquals(AyahKey(2, 66), yellow?.key)
            assertEquals(10, yellow?.page)
            assertEquals(listOf(YELLOW_ID), slots.filter { it.placed != null }.map { it.id })
        }

    @Test
    fun tappingABookmarkPlacesItHereThenReportsDone() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(GREEN_ID to AyahKey(1, 1)))
            val viewModel = viewModel(bookmarks = bookmarks)
            var done = 0

            viewModel.toggleBookmark(GREEN_ID) { done++ }

            assertEquals(mapOf(GREEN_ID to ayah), bookmarks.placed)
            assertEquals(1, done)
        }

    @Test
    fun tappingTheBookmarkThatMarksThisAyahTakesItOff() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(RED_ID to ayah, YELLOW_ID to ayah))
            val viewModel = viewModel(bookmarks = bookmarks)

            viewModel.toggleBookmark(RED_ID) {}

            assertEquals(mapOf(YELLOW_ID to ayah), bookmarks.placed)
            assertEquals(4, bookmarks.all.size)
        }

    @Test
    fun aNewBookmarkIsCreatedOnThisAyahThenReportsDone() =
        runTest {
            val bookmarks = FakeBookmarkRepository()
            var done = false

            viewModel(bookmarks = bookmarks).createBookmark("المراجعة", PURPLE) { done = true }

            val created = bookmarks.all.last()
            assertEquals("المراجعة", created.name)
            assertEquals(PURPLE, created.color)
            assertEquals(ayah, created.placement?.key)
            assertEquals(true, done)
        }

    @Test
    fun aFailedWriteStillReportsDone() =
        runTest {
            val bookmarks = FakeBookmarkRepository().apply { failing = true }
            var done = 0

            val viewModel = viewModel(bookmarks = bookmarks)
            viewModel.toggleBookmark(RED_ID) { done++ }
            viewModel.createBookmark("", RED) { done++ }

            assertEquals(emptyMap(), bookmarks.placed)
            assertEquals(2, done)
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
