package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.study.StudySession
import com.haithamassoli.aywabayan.ui.study.TafsirScreen
import com.haithamassoli.aywabayan.ui.study.loadOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface TafsirUiState {
    data object Loading : TafsirUiState

    /** Nothing could be read from the pack. */
    data object Unavailable : TafsirUiState

    data class Loaded(
        /** Uthmani text of the ayah, or `null` when it could not be read. */
        val ayahText: String?,
        val sections: List<TafsirSection>,
        val selected: TafsirSectionKey,
    ) : TafsirUiState {
        val selectedSection: TafsirSection get() = sections.first { it.key == selected }
    }
}

/**
 * State of [TafsirScreen] for one [ayah]: all tafsir books plus the ayah's i'rab and occasions of revelation.
 * Opens on the section picked last in this session ([StudySession]), else on المختصر.
 */
internal class TafsirViewModel(
    private val ayah: AyahKey,
    private val studyRepository: StudyRepository,
    private val downloadedTafsirRepository: DownloadedTafsirRepository,
    private val session: StudySession,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("Tafsir")
    private val mutableState = MutableStateFlow<TafsirUiState>(TafsirUiState.Loading)
    val state: StateFlow<TafsirUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val books = async { log.loadOrNull("tafsir books") { studyRepository.tafsirBooks() } }
            val entries = async { log.loadOrNull("tafsirs of $ayah") { studyRepository.tafsirs(ayah) } }
            val study = async { log.loadOrNull("study of $ayah") { studyRepository.ayah(ayah) } }
            val downloaded =
                async {
                    log.loadOrNull("downloaded tafsirs of $ayah") { downloadedTafsirRepository.downloadedTafsirs(ayah) }
                }
            val sections =
                tafsirSections(
                    books.await().orEmpty(),
                    entries.await().orEmpty(),
                    study.await(),
                    downloaded.await().orEmpty(),
                )
            mutableState.value =
                if (sections.isEmpty()) {
                    TafsirUiState.Unavailable
                } else {
                    val remembered = session.lastTafsirSection.value?.takeIf { key -> sections.any { it.key == key } }
                    TafsirUiState.Loaded(study.await()?.textUthmani, sections, remembered ?: sections.first().key)
                }
        }
    }

    fun select(key: TafsirSectionKey) {
        val loaded = mutableState.value as? TafsirUiState.Loaded ?: return
        if (loaded.sections.none { it.key == key }) return
        mutableState.value = loaded.copy(selected = key)
        session.lastTafsirSection.value = key
    }
}
