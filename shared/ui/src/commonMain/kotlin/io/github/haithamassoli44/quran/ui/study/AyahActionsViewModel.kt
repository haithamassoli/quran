package io.github.haithamassoli44.quran.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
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
    /** Whether the ayah is starred (تمييز بنجمة), i.e. listed in the index drawer's «مميزة بنجمة» tab. */
    val isStarred: Boolean = false,
    /** Uthmani text; sharing is possible once it is known. */
    val ayahText: String? = null,
    /** The first tafsir of the ayah (المختصر), previewed under the library row. */
    val tafsirPreview: TafsirEntry? = null,
)

/**
 * State of [AyahActionsSheet] for one [ayah].
 *
 * A star is the one kind of mark this release has: it is stored by [BookmarkRepository] and is what the index
 * drawer lists under «مميزة بنجمة» and the page draws as a star badge. Coloured bookmarks (الفواصل) come later as
 * a separate store.
 */
internal class AyahActionsViewModel(
    private val ayah: AyahKey,
    private val studyRepository: StudyRepository,
    private val bookmarkRepository: BookmarkRepository,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("AyahActions")
    private val loaded = MutableStateFlow(AyahActionsUiState(ayah))

    val state: StateFlow<AyahActionsUiState> =
        combine(loaded, bookmarkRepository.isBookmarked(ayah)) { content, starred ->
            content.copy(isStarred = starred)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, loaded.value)

    init {
        // Independent sources: each part shows up as soon as it is read.
        viewModelScope.launch {
            val text = log.loadOrNull("text of $ayah") { studyRepository.ayah(ayah) }
            loaded.update { it.copy(ayahText = text?.textUthmani) }
        }
        viewModelScope.launch {
            val tafsirs = log.loadOrNull("tafsir of $ayah") { studyRepository.tafsirs(ayah) }
            loaded.update { it.copy(tafsirPreview = tafsirs?.firstOrNull()) }
        }
    }

    fun toggleStar() {
        viewModelScope.launch {
            val starred = bookmarkRepository.toggle(ayah)
            log.d { "Star on $ayah: $starred" }
        }
    }
}
