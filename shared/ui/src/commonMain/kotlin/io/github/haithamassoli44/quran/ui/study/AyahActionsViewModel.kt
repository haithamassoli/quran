package io.github.haithamassoli44.quran.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.study.StudyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the ayah sheet shows besides its fixed rows. Loaded parts stay `null` until they arrive (or on failure). */
internal data class AyahActionsUiState(
    val ayah: AyahKey,
    val isBookmarked: Boolean = false,
    /** Page the ayah starts on, for the bookmark row's subtitle. */
    val page: Int? = null,
    /** Uthmani text; sharing is possible once it is known. */
    val ayahText: String? = null,
    /** The first tafsir of the ayah (المختصر), previewed under the library row. */
    val tafsirPreview: TafsirEntry? = null,
)

/** State of [AyahActionsSheet] for one [ayah]. */
internal class AyahActionsViewModel(
    private val ayah: AyahKey,
    private val studyRepository: StudyRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val mushafRepository: MushafRepository,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("AyahActions")
    private val loaded = MutableStateFlow(AyahActionsUiState(ayah))

    val state: StateFlow<AyahActionsUiState> =
        combine(loaded, bookmarkRepository.isBookmarked(ayah)) { content, bookmarked ->
            content.copy(isBookmarked = bookmarked)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, loaded.value)

    init {
        // Three independent sources: each part shows up as soon as it is read.
        viewModelScope.launch {
            val page = log.loadOrNull("page of $ayah") { mushafRepository.pageOf(ayah) }
            loaded.update { it.copy(page = page) }
        }
        viewModelScope.launch {
            val text = log.loadOrNull("text of $ayah") { studyRepository.ayah(ayah) }
            loaded.update { it.copy(ayahText = text?.textUthmani) }
        }
        viewModelScope.launch {
            val tafsirs = log.loadOrNull("tafsir of $ayah") { studyRepository.tafsirs(ayah) }
            loaded.update { it.copy(tafsirPreview = tafsirs?.firstOrNull()) }
        }
    }

    fun toggleBookmark() {
        viewModelScope.launch {
            val bookmarked = bookmarkRepository.toggle(ayah)
            log.d { "Bookmark on $ayah: $bookmarked" }
        }
    }
}
