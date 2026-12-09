package io.github.haithamassoli44.quran.ui.study.tafsir

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.ui.study.StudySession
import io.github.haithamassoli44.quran.ui.testing.FakeStudyRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import io.github.haithamassoli44.quran.ui.testing.TestTafsirBooks
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class TafsirViewModelTest : MainDispatcherTest() {
    private val ayah = AyahKey(2, 67)
    private val session = StudySession()
    private val repository =
        FakeStudyRepository(
            ayahs =
                mapOf(ayah to AyahStudy(ayah, "وَإِذۡ قَالَ", irab = "irab text", nozool = null, tajweedNotes = null)),
            tafsirTexts = mapOf(ayah to mapOf(1 to "mokhtasar", 2 to "moyassar")),
        )

    private fun viewModel(study: FakeStudyRepository = repository) = TafsirViewModel(ayah, study, session, logger)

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
}
