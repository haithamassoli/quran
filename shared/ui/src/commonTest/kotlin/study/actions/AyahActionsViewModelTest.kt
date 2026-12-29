package com.haithamassoli.aywabayan.ui.study.actions

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor.BLUE
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor.GREEN
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor.PURPLE
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor.RED
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor.YELLOW
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkChange
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.GREEN_ID
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.RED_ID
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.YELLOW_ID
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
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
        source: String? = null,
    ) = AyahActionsViewModel(ayah, source, study, mushaf, bookmarks, logger)

    @Test
    fun loadsTheFirstTafsir() =
        runTest {
            val state = viewModel().state.value

            assertEquals(ayah, state.ayah)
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
    fun aBookmarkWriteOutlivesItsViewModel() =
        runTest {
            // The word panel clears the actions of an ayah as soon as the reader steps to the next one.
            val gate = CompletableDeferred<Unit>()
            val bookmarks = FakeBookmarkRepository().apply { this.gate = gate }
            val store = ViewModelStore()
            val viewModel =
                ViewModelProvider.create(
                    store,
                    viewModelFactory { initializer { viewModel(bookmarks = bookmarks) } },
                )[AyahActionsViewModel::class]
            var done = 0

            viewModel.toggleBookmark(GREEN_ID) { done++ }
            store.clear()
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(mapOf(GREEN_ID to ayah), bookmarks.placed)
            assertEquals(0, done)
        }

    @Test
    fun aSecondTapWhileTheFirstStillWritesTakesTheBookmarkOffAgain() =
        runTest {
            // Two quick taps on the quick bookmark: the second must see what the first placed, not the list shown
            // before either, or it would place the bookmark a second time.
            val gate = CompletableDeferred<Unit>()
            val bookmarks = FakeBookmarkRepository().apply { this.gate = gate }
            val viewModel = viewModel(bookmarks = bookmarks)

            viewModel.toggleBookmark(GREEN_ID) {}
            viewModel.toggleBookmark(GREEN_ID) {}
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(emptyMap(), bookmarks.placed)
        }

    @Test
    fun aTapOnTheNextAyahLandsAfterAWriteStillRunningOnThisOne() =
        runTest {
            // The panel steps to the next ayah while the bookmark is still being placed here; the tap there is the
            // newer one, so the bookmark must end on the next ayah.
            val gate = CompletableDeferred<Unit>()
            val bookmarks = FakeBookmarkRepository().apply { this.gate = gate }
            val next = AyahKey(2, 68)
            val here = viewModel(bookmarks = bookmarks)
            val there = AyahActionsViewModel(next, null, FakeStudyRepository(), mushaf, bookmarks, logger)

            here.toggleBookmark(GREEN_ID) {}
            there.toggleBookmark(GREEN_ID) {}
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(mapOf(GREEN_ID to next), bookmarks.placed)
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
    fun aMoveAndARemovalAreToldWithTheirWayBackAndAFirstPlaceIsNot() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(GREEN_ID to AyahKey(1, 1)))
            val viewModel = viewModel(bookmarks = bookmarks)
            val told = mutableListOf<BookmarkChange>()

            viewModel.toggleBookmark(RED_ID, told::add) {}
            assertEquals(0, told.size, "nothing was lost")

            viewModel.toggleBookmark(GREEN_ID, told::add) {}
            told.single().undo()
            assertEquals(AyahKey(1, 1), bookmarks.placed[GREEN_ID])

            viewModel.toggleBookmark(RED_ID, told::add) {}
            assertEquals(listOf(false, true), told.map { it.takenOff })
            assertEquals(true, told.last().undo())
            assertEquals(ayah, bookmarks.placed[RED_ID])
            assertEquals(false, told.last().undo(), "it is no longer where that tap left it")
        }

    @Test
    fun aBookmarkMovesBetweenTheAyahAndItsTafsirInsteadOfComingOff() =
        runTest {
            val bookmarks = FakeBookmarkRepository(initial = mapOf(RED_ID to ayah))

            viewModel(bookmarks = bookmarks, source = "saadi").toggleBookmark(RED_ID) {}
            assertEquals("saadi", bookmarks.all[0].placement?.source)

            viewModel(bookmarks = bookmarks, source = "saadi").toggleBookmark(RED_ID) {}
            assertEquals(emptyMap(), bookmarks.placed)

            viewModel(bookmarks = bookmarks, source = "saadi").createBookmark("", PURPLE) {}
            assertEquals(
                "saadi",
                bookmarks.all
                    .last()
                    .placement
                    ?.source,
            )
        }

    @Test
    fun theAyahsTextIsReadForCopyingAndATafsirsActionsPreviewNoTafsir() =
        runTest {
            assertEquals(TEXT, viewModel().state.value.ayahText)
            val tafsir = viewModel(source = "saadi").state.value
            assertEquals(TEXT, tafsir.ayahText)
            assertNull(tafsir.tafsirPreview)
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

            assertNull(state.tafsirPreview)
        }

    private companion object {
        const val TEXT = "وَإِذۡ قَالَ مُوسَىٰ"
    }
}
