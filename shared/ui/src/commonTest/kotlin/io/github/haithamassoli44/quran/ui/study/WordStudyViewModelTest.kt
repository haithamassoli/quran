package io.github.haithamassoli44.quran.ui.study

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.ui.testing.FakeStudyRepository
import io.github.haithamassoli44.quran.ui.testing.FakeWordAudioPlayer
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import io.github.haithamassoli44.quran.ui.testing.testWordStudy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class WordStudyViewModelTest : MainDispatcherTest() {
    private val word = WordRef(AyahKey(2, 67), 2)
    private val player = FakeWordAudioPlayer()
    private val session = StudySession()

    private fun viewModel(
        study: FakeStudyRepository = FakeStudyRepository(words = mapOf(word to testWordStudy(word))),
    ) = WordStudyViewModel(word, study, player, session, logger)

    @Test
    fun loadsTheWordWithEveryTabThatHasContent() =
        runTest {
            val state = assertIs<WordStudyUiState.Loaded>(viewModel().state.value)

            assertEquals(word, state.study.ref)
            assertEquals(WordTab.entries, state.tabs)
            assertEquals(WordTab.MEANING, state.selectedTab)
        }

    @Test
    fun hidesEmptyTabsAndSelectsTheFirstRemainingOne() =
        runTest {
            val study = testWordStudy(word).copy(meaning = null, irab = "-")
            val state =
                assertIs<WordStudyUiState.Loaded>(
                    viewModel(FakeStudyRepository(words = mapOf(word to study))).state.value,
                )

            assertEquals(listOf(WordTab.SARF, WordTab.RASM, WordTab.QIRAAT, WordTab.STATS), state.tabs)
            assertEquals(WordTab.SARF, state.selectedTab)
        }

    @Test
    fun aMissingWordIsUnavailable() =
        runTest {
            assertEquals(WordStudyUiState.Unavailable, viewModel(FakeStudyRepository()).state.value)
        }

    @Test
    fun anUnreadablePackIsUnavailable() =
        runTest {
            val study = FakeStudyRepository(failure = IllegalStateException("pack missing"))

            assertEquals(WordStudyUiState.Unavailable, viewModel(study).state.value)
        }

    @Test
    fun selectingATabShowsItAndCarriesOverToTheNextWord() =
        runTest {
            val first = viewModel()
            first.selectTab(WordTab.IRAB)

            assertEquals(WordTab.IRAB, assertIs<WordStudyUiState.Loaded>(first.state.value).selectedTab)
            assertEquals(WordTab.IRAB, assertIs<WordStudyUiState.Loaded>(viewModel().state.value).selectedTab)
        }

    @Test
    fun aRememberedTabTheWordLacksFallsBackToTheFirstTab() =
        runTest {
            session.lastWordTab.value = WordTab.RASM
            val study = testWordStudy(word).copy(rasm = null)

            val state =
                assertIs<WordStudyUiState.Loaded>(
                    viewModel(FakeStudyRepository(words = mapOf(word to study))).state.value,
                )

            assertEquals(WordTab.MEANING, state.selectedTab)
        }

    @Test
    fun selectingAHiddenTabIsIgnored() =
        runTest {
            val study = testWordStudy(word).copy(rasm = null)
            val viewModel = viewModel(FakeStudyRepository(words = mapOf(word to study)))

            viewModel.selectTab(WordTab.RASM)

            assertEquals(WordTab.MEANING, assertIs<WordStudyUiState.Loaded>(viewModel.state.value).selectedTab)
            assertEquals(null, session.lastWordTab.value)
        }

    @Test
    fun playbackStreamsTheWordAudio() =
        runTest {
            val viewModel = viewModel()

            viewModel.togglePlayback()

            assertEquals(listOf("https://resources.surahpedia.com/Word_by-Word/2/002067002.mp3"), player.toggled)
        }

    @Test
    fun playbackWaitsForTheWord() =
        runTest {
            viewModel(FakeStudyRepository()).togglePlayback()

            assertEquals(emptyList(), player.toggled)
        }

    @Test
    fun exposesThePlayerState() =
        runTest {
            val viewModel = viewModel()

            player.state.value = PlaybackState.LOADING

            assertEquals(PlaybackState.LOADING, viewModel.playback.value)
        }

    @Test
    fun closingTheSheetReleasesThePlayer() =
        runTest {
            val store = ViewModelStore()
            ViewModelProvider
                .create(store, viewModelFactory { initializer { viewModel() } })[WordStudyViewModel::class]

            store.clear()

            assertTrue(player.released)
        }
}
