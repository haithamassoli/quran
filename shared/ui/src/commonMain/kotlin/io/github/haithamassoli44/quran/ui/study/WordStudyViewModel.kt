package io.github.haithamassoli44.quran.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.study.StudyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface WordStudyUiState {
    data object Loading : WordStudyUiState

    /** The pack has no row for the word, or could not be read. */
    data object Unavailable : WordStudyUiState

    data class Loaded(
        val study: WordStudy,
        /** Only the tabs with content; may be empty. */
        val tabs: List<WordTab>,
        /** One of [tabs], or `null` when [tabs] is empty. */
        val selectedTab: WordTab?,
    ) : WordStudyUiState
}

/**
 * State of [WordStudySheet] for one [word]. Owns the [player] of the word's recitation and releases it when the
 * sheet closes (the sheet scopes this view model to itself, see [rememberSheetViewModelStoreOwner]).
 */
internal class WordStudyViewModel(
    private val word: WordRef,
    private val studyRepository: StudyRepository,
    private val player: WordAudioPlayer,
    private val session: StudySession,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("WordStudy")
    private val mutableState = MutableStateFlow<WordStudyUiState>(WordStudyUiState.Loading)
    val state: StateFlow<WordStudyUiState> = mutableState.asStateFlow()

    val playback: StateFlow<PlaybackState> get() = player.state

    init {
        viewModelScope.launch {
            val study = log.loadOrNull("word $word") { studyRepository.word(word) }
            mutableState.value =
                if (study == null) {
                    WordStudyUiState.Unavailable
                } else {
                    val tabs = study.availableTabs()
                    // Keep the tab the reader studies across words, e.g. i'rab word after word.
                    val remembered = session.lastWordTab.value?.takeIf { it in tabs }
                    WordStudyUiState.Loaded(study, tabs, remembered ?: tabs.firstOrNull())
                }
        }
    }

    fun selectTab(tab: WordTab) {
        val loaded = mutableState.value as? WordStudyUiState.Loaded ?: return
        if (tab !in loaded.tabs) return
        mutableState.value = loaded.copy(selectedTab = tab)
        session.lastWordTab.value = tab
    }

    /** Plays the word, or stops it when it is playing. Does nothing until the word has loaded. */
    fun togglePlayback() {
        val loaded = mutableState.value as? WordStudyUiState.Loaded ?: return
        player.toggle(loaded.study.audioUrl)
    }

    override fun onCleared() {
        player.release()
    }
}
