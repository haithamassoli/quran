package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.ui.study.StudySession
import com.haithamassoli.aywabayan.ui.study.studyDocument
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.TestTafsirBooks
import com.haithamassoli.aywabayan.ui.testing.testBook
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class TafsirViewModelTest : MainDispatcherTest() {
    private val ayah = AyahKey(2, 67)
    private val session = StudySession()
    private val repository =
        FakeStudyRepository(
            ayahs =
                mapOf(ayah to AyahStudy(ayah, "وَإِذۡ قَالَ", irab = "irab text", nozool = null, tajweedNotes = null)),
            tafsirTexts = mapOf(ayah to mapOf(1 to "mokhtasar", 2 to "moyassar")),
        )

    private val downloadedRepository = FakeDownloadedTafsirRepository()

    private fun viewModel(
        study: FakeStudyRepository = repository,
        parseDispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
        requested: String? = null,
    ) = TafsirViewModel(ayah, requested, study, downloadedRepository, session, logger, parseDispatcher)

    @Test
    fun opensOnAlMukhtasarWithEveryBookAndTheAyahSections() =
        runTest {
            val state = assertIs<TafsirUiState.Loaded>(viewModel().state.value)

            assertEquals("وَإِذۡ قَالَ", state.ayahText)
            assertEquals(
                listOf(
                    TafsirSection.Book(TestTafsirBooks[0], "mokhtasar"),
                    TafsirSection.Book(TestTafsirBooks[1], "moyassar"),
                    TafsirSection.Book(TestTafsirBooks[2], null),
                    TafsirSection.Irab("irab text"),
                ),
                state.sections,
            )
            assertEquals(TafsirSectionKey.Book(1), state.selected)
            assertEquals("mokhtasar", state.selectedSection.text)
        }

    @Test
    fun selectingASectionShowsItsText() =
        runTest {
            val viewModel = viewModel()

            viewModel.select(TafsirSectionKey.Irab)

            assertEquals("irab text", assertIs<TafsirUiState.Loaded>(viewModel.state.value).selectedSection.text)
        }

    @Test
    fun onlyTheSelectedSectionIsParsedAndOnlyOnce() =
        runTest {
            val parses = CountingDispatcher()
            val viewModel = viewModel(parseDispatcher = parses)
            assertEquals(studyDocument("mokhtasar", segmented = true), viewModel.loaded().document)
            assertEquals(1, parses.count)

            viewModel.select(TafsirSectionKey.Book(2))
            assertEquals(studyDocument("moyassar", segmented = true), viewModel.loaded().document)
            viewModel.select(TafsirSectionKey.Book(1))
            assertEquals(studyDocument("mokhtasar", segmented = true), viewModel.loaded().document)
            // A book without an entry for the ayah has nothing to parse.
            viewModel.select(TafsirSectionKey.Book(3))
            assertEquals(null, viewModel.loaded().document)

            assertEquals(2, parses.count)
        }

    @Test
    fun theTabsShowBeforeTheSelectedTextIsParsed() =
        runTest {
            val viewModel = viewModel(parseDispatcher = StandardTestDispatcher(testScheduler))
            assertEquals(TafsirSectionKey.Book(1), viewModel.loaded().selected)
            assertEquals(null, viewModel.loaded().document)

            testScheduler.advanceUntilIdle()

            assertEquals(studyDocument("mokhtasar", segmented = true), viewModel.loaded().document)
        }

    @Test
    fun aTextParsedAfterItsTabWasLeftDoesNotShowUnderAnotherTab() =
        runTest {
            val viewModel = viewModel(parseDispatcher = StandardTestDispatcher(testScheduler))

            viewModel.select(TafsirSectionKey.Irab)
            testScheduler.advanceUntilIdle()

            assertEquals(TafsirSectionKey.Irab, viewModel.loaded().selected)
            assertEquals(studyDocument("irab text", segmented = true), viewModel.loaded().document)
        }

    @Test
    fun theLastChosenBookIsRememberedForTheNextAyah() =
        runTest {
            viewModel().select(TafsirSectionKey.Book(2))

            assertEquals(TafsirSectionKey.Book(2), assertIs<TafsirUiState.Loaded>(viewModel().state.value).selected)
        }

    @Test
    fun aRememberedSectionTheAyahLacksFallsBackToTheFirstBook() =
        runTest {
            session.lastTafsirSection.value = TafsirSectionKey.Nozool

            assertEquals(TafsirSectionKey.Book(1), assertIs<TafsirUiState.Loaded>(viewModel().state.value).selected)
        }

    @Test
    fun selectingAMissingSectionIsIgnored() =
        runTest {
            val viewModel = viewModel()

            viewModel.select(TafsirSectionKey.Nozool)

            assertEquals(TafsirSectionKey.Book(1), assertIs<TafsirUiState.Loaded>(viewModel.state.value).selected)
            assertEquals(null, session.lastTafsirSection.value)
        }

    @Test
    fun anUnreadablePackIsUnavailable() =
        runTest {
            val study = FakeStudyRepository(failure = IllegalStateException("pack missing"))

            assertEquals(TafsirUiState.Unavailable, viewModel(study).state.value)
        }

    @Test
    fun aBookInstalledWhileTheScreenIsOpenGetsATab() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            val viewModel = viewModel()
            assertTrue(viewModel.loaded().sections.none { it.key == qurtubi })

            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)

            val sections = viewModel.loaded().sections
            assertEquals(TafsirSection.Book(testBook("qurtubi"), "qurtubi text"), sections[TestTafsirBooks.size])
            assertEquals(TafsirSectionKey.Book(1), viewModel.loaded().selected)
        }

    @Test
    fun aBookDeletedWhileTheScreenIsOpenLosesItsTab() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            val viewModel = viewModel()
            assertTrue(viewModel.loaded().sections.any { it.key == qurtubi })

            downloadedRepository.setState("qurtubi", TafsirDownloadState.NotDownloaded)

            assertTrue(viewModel.loaded().sections.none { it.key == qurtubi })
        }

    @Test
    fun deletingTheSelectedBookSelectsTheFirstSection() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            val viewModel = viewModel()
            viewModel.select(qurtubi)

            downloadedRepository.setState("qurtubi", TafsirDownloadState.NotDownloaded)

            assertEquals(TafsirSectionKey.Book(1), viewModel.loaded().selected)
            assertEquals("mokhtasar", viewModel.loaded().selectedSection.text)
        }

    @Test
    fun anotherBookStaysSelectedWhenABookIsInstalledOrDeleted() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setText("jalalayn", ayah, "jalalayn text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            val viewModel = viewModel()
            viewModel.select(TafsirSectionKey.Book(2))

            downloadedRepository.setState("jalalayn", TafsirDownloadState.Downloaded)
            downloadedRepository.setState("qurtubi", TafsirDownloadState.NotDownloaded)

            assertEquals(TafsirSectionKey.Book(2), viewModel.loaded().selected)
        }

    @Test
    fun aRememberedDownloadedBookIsSelectedOnceTheDownloadedBooksAreRead() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            session.lastTafsirSection.value = qurtubi

            assertEquals(qurtubi, viewModel().loaded().selected)
        }

    @Test
    fun aSavedMarkOpensItsOwnSourceRatherThanTheRememberedOne() =
        runTest {
            session.lastTafsirSection.value = TafsirSectionKey.Book(2)

            assertEquals(TafsirSectionKey.Irab, viewModel(requested = TafsirSource.Irab.id).loaded().selected)
            assertEquals(TafsirSectionKey.Book(1), viewModel(requested = "mokhtasar").loaded().selected)
            // Opening on a mark is not a choice of the reader's: the next ayah opens on the remembered book.
            assertEquals(TafsirSectionKey.Book(2), session.lastTafsirSection.value)
        }

    @Test
    fun aSavedMarkOnADownloadedBookWaitsForTheDownloadedBooks() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)

            val state = viewModel(requested = "qurtubi").loaded()

            assertEquals(qurtubi, state.selected)
            assertNull(state.missingSource)
        }

    @Test
    fun aSavedMarkOnADeletedBookSaysSoUntilTheReaderPicksATab() =
        runTest {
            val viewModel = viewModel(requested = "qurtubi")

            assertEquals("qurtubi", viewModel.loaded().missingSource)
            assertEquals(TafsirSectionKey.Book(1), viewModel.loaded().selected)

            viewModel.select(TafsirSectionKey.Book(2))
            assertNull(viewModel.loaded().missingSource)
        }

    @Test
    fun aSavedMarkOnAnInstalledBookThatCannotBeReadShowsOnlyTheReadingIssue() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            downloadedRepository.unreadable += "qurtubi"

            val state = viewModel(requested = "qurtubi").loaded()

            assertNull(state.missingSource)
            assertEquals(listOf("qurtubi"), state.issues.map { it.book.slug })
        }

    @Test
    fun aSavedMarkOnASourceThatComesWithTheAppIsNeverOfferedForDownload() =
        runTest {
            // The ayah has no occasions of revelation in this pack: the screen opens on the first book, silently.
            val state = viewModel(requested = TafsirSource.Nozool.id).loaded()

            assertNull(state.missingSource)
            assertEquals(TafsirSectionKey.Book(1), state.selected)
        }

    @Test
    fun aSavedMarkOnADownloadedBookIsNotCalledDeletedWhenTheDownloadedBooksCannotBeRead() =
        runTest {
            downloadedRepository.readFailure = IllegalStateException("disk error")

            assertNull(viewModel(requested = "qurtubi").loaded().missingSource)
        }

    @Test
    fun downloadProgressDoesNotReloadTheDownloadedBooks() =
        runTest {
            val viewModel = viewModel()
            val calls = downloadedRepository.downloadedTafsirsCalls
            val before = viewModel.state.value

            downloadedRepository.setState("qurtubi", TafsirDownloadState.Queued)
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloading(0.25f))
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloading(0.75f))

            assertEquals(calls, downloadedRepository.downloadedTafsirsCalls)
            assertEquals(before, viewModel.state.value)
        }

    @Test
    fun theBundledBooksStayWhenTheDownloadedBooksCannotBeRead() =
        runTest {
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            downloadedRepository.readFailure = IllegalStateException("disk error")

            val state = viewModel().loaded()

            assertEquals(
                TestTafsirBooks.map {
                    TafsirSectionKey.Book(it.id)
                } + TafsirSectionKey.Irab,
                state.sections.map { it.key },
            )
            assertEquals(TafsirSectionKey.Book(1), state.selected)
        }

    @Test
    fun anUnreadableDownloadedBookIsLeftOutAndTheOthersShown() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setText("jalalayn", ayah, "jalalayn text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            downloadedRepository.setState("jalalayn", TafsirDownloadState.Downloaded)
            downloadedRepository.unreadable += "qurtubi"

            val loaded = viewModel().loaded()
            val keys = loaded.sections.map { it.key }

            assertTrue(qurtubi !in keys)
            assertTrue(TafsirSectionKey.Book(testBook("jalalayn").id) in keys)
            assertEquals(listOf("qurtubi" to false), loaded.issues.map { it.book.slug to it.damaged })
        }

    @Test
    fun retryingReadsABookThatFailedBeforeWithoutAnyInstallOrDeletion() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Downloaded)
            downloadedRepository.unreadable += "qurtubi"
            val viewModel = viewModel()
            assertTrue(qurtubi !in viewModel.loaded().sections.map { it.key })

            downloadedRepository.unreadable -= "qurtubi"
            viewModel.retry()

            assertTrue(qurtubi in viewModel.loaded().sections.map { it.key })
            assertEquals(emptyList(), viewModel.loaded().issues)
        }

    @Test
    fun aDamagedBookIsNamedAndItsReinstallBringsItsTabBack() =
        runTest {
            downloadedRepository.setText("qurtubi", ayah, "qurtubi text")
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Damaged)
            val viewModel = viewModel()
            assertEquals(listOf("qurtubi" to true), viewModel.loaded().issues.map { it.book.slug to it.damaged })

            downloadedRepository.download("qurtubi")

            assertTrue(qurtubi in viewModel.loaded().sections.map { it.key })
            assertEquals(emptyList(), viewModel.loaded().issues)
        }

    @Test
    fun deletingADamagedBookClearsItsNotice() =
        runTest {
            downloadedRepository.setState("qurtubi", TafsirDownloadState.Damaged)
            val viewModel = viewModel()

            downloadedRepository.delete("qurtubi")

            assertEquals(emptyList(), viewModel.loaded().issues)
        }

    private fun TafsirViewModel.loaded() = assertIs<TafsirUiState.Loaded>(state.value)

    /** Runs each parse at once, as [Dispatchers.Unconfined] would, and counts them. */
    private class CountingDispatcher : CoroutineDispatcher() {
        var count = 0

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            count++
            block.run()
        }
    }

    private companion object {
        val qurtubi = TafsirSectionKey.Book(testBook("qurtubi").id)
    }
}
