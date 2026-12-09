package io.github.haithamassoli44.quran.ui.study.actions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.study.StudyRepository
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkSlot
import io.github.haithamassoli44.quran.ui.bookmarks.bookmarkSlots
import io.github.haithamassoli44.quran.ui.study.AyahActionsSheet
import io.github.haithamassoli44.quran.ui.study.loadOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the ayah sheet shows besides its fixed rows. Loaded parts stay `null` until they arrive (or on failure). */
internal data class AyahActionsUiState(
    val ayah: AyahKey,
    /** Every bookmark (الفواصل) and the ayah it marks; `null` while they load. */
    val bookmarks: List<BookmarkSlot>? = null,
    /** Uthmani text; sharing is possible once it is known. */
    val ayahText: String? = null,
    /** The first tafsir of the ayah (المختصر), previewed under the library row. */
    val tafsirPreview: TafsirEntry? = null,
)

/**
 * State of [AyahActionsSheet] for one [ayah].
 *
 * The sheet's bookmark card places the bookmarks (الفواصل) of [BookmarkRepository]: each marks one ayah, which
 * the index drawer lists under «الفواصل» and the page highlights in the bookmark's colour.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AyahActionsViewModel(
    private val ayah: AyahKey,
    private val studyRepository: StudyRepository,
    private val mushafRepository: MushafRepository,
    private val bookmarkRepository: BookmarkRepository,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("AyahActions")
    private val loaded = MutableStateFlow(AyahActionsUiState(ayah))

    private val bookmarks =
        bookmarkRepository.bookmarks
            .mapLatest { list ->
                bookmarkSlots(list) { key -> log.loadOrNull("page of $key") { mushafRepository.pageOf(key) } }
            }.onStart<List<BookmarkSlot>?> { emit(null) }

    val state: StateFlow<AyahActionsUiState> =
        combine(loaded, bookmarks) { content, slots -> content.copy(bookmarks = slots) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, loaded.value)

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

    /**
     * Places the bookmark [id] on this ayah, or takes it off when it marks this ayah already, then calls [onDone].
     * The sheet closes in [onDone], which clears this view model: it must not be called before the write is done,
     * or closing the sheet would cancel it.
     */
    fun toggleBookmark(
        id: Long,
        onDone: () -> Unit,
    ) {
        val current =
            state.value.bookmarks
                ?.firstOrNull { it.id == id }
                ?.placed
                ?.key
        write("change bookmark $id", onDone) {
            if (current == ayah) {
                bookmarkRepository.unplace(id)
                log.d { "Took bookmark $id off $ayah" }
            } else {
                bookmarkRepository.place(id, ayah)
                log.d { "Placed bookmark $id on $ayah" }
            }
        }
    }

    /** Creates a bookmark (from «فاصل جديد…») and places it on this ayah, then calls [onDone] as [toggleBookmark]. */
    fun createBookmark(
        name: String,
        color: BookmarkColor,
        onDone: () -> Unit,
    ) {
        write("create a bookmark", onDone) {
            val id = bookmarkRepository.create(name, color)
            bookmarkRepository.place(id, ayah)
            log.d { "Created bookmark $id on $ayah" }
        }
    }

    private fun write(
        what: String,
        onDone: () -> Unit,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.e(e) { "Could not $what for $ayah" }
            }
            onDone()
        }
    }
}
