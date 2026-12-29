package com.haithamassoli.aywabayan.ui.study.actions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkPlacement
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkChange
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkSlot
import com.haithamassoli.aywabayan.ui.bookmarks.bookmarkSlots
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.study.AyahActionsSheet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the ayah sheet shows besides its fixed rows. Loaded parts stay `null` until they arrive (or on failure). */
internal data class AyahActionsUiState(
    val ayah: AyahKey,
    /** Every bookmark (الفواصل) and the ayah it marks; `null` while they load. */
    val bookmarks: List<BookmarkSlot>? = null,
    /** The first tafsir of the ayah (المختصر), previewed under the library row; never for a tafsir's actions. */
    val tafsirPreview: TafsirEntry? = null,
    /** The Uthmani text of the ayah, for «نسخ الآية»; `null` until read, or when it cannot be read. */
    val ayahText: String? = null,
)

/**
 * State of [AyahActionsSheet] for one [ayah], or of the actions of one of its tafsirs ([source], a
 * [com.haithamassoli.aywabayan.ui.study.tafsir.TafsirSource.id]).
 *
 * The sheet's bookmark card places the bookmarks (الفواصل) of [BookmarkRepository]: each marks one ayah, or a
 * tafsir of one, which the index drawer lists under «الفواصل» and the page highlights in the bookmark's colour.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AyahActionsViewModel(
    private val ayah: AyahKey,
    private val source: String?,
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
        viewModelScope.launch {
            val text = log.loadOrNull("text of $ayah") { studyRepository.ayahTexts(ayah.surah, ayah.ayah..ayah.ayah) }
            loaded.update { it.copy(ayahText = text?.firstOrNull()?.uthmani) }
        }
        if (source == null) {
            viewModelScope.launch {
                val tafsirs = log.loadOrNull("tafsir of $ayah") { studyRepository.tafsirs(ayah) }
                loaded.update { it.copy(tafsirPreview = tafsirs?.firstOrNull()) }
            }
        }
    }

    /**
     * Places the bookmark [id] on this ayah or tafsir, or takes it off when it marks it already, then calls [onDone].
     * A bookmark on the ayah moves to its tafsir, and the other way round. [onChanged] is told of a place the
     * bookmark lost, also when this view model was cleared meanwhile: the place is lost all the same.
     *
     * The sheet closes in [onDone], which clears this view model. The write itself is not cancelled when that happens
     * earlier (only [onDone] is skipped): the word study panel keeps one of these per ayah it shows, and a reader who
     * sets the bookmark and at once steps to the next ayah clears it mid-write.
     *
     * Whether the bookmark marks the ayah is read from the repository when the write starts, not from [state]: two
     * quick taps would otherwise both see it off and place it twice, where the second tap means to take it off.
     */
    fun toggleBookmark(
        id: Long,
        onChanged: (BookmarkChange) -> Unit = {},
        onDone: () -> Unit,
    ) {
        write("change bookmark $id", onDone) {
            val bookmark = bookmarkRepository.bookmarks.first().firstOrNull { it.id == id }
            val before = bookmark?.placement
            val takenOff = before?.key == ayah && before.source == source
            val after =
                if (takenOff) {
                    bookmarkRepository.unplace(id)
                    null
                } else {
                    bookmarkRepository.place(id, ayah, source)
                }
            log.d { "Bookmark $id ${if (takenOff) "taken off" else "placed on"} $ayah ${source.orEmpty()}" }
            if (before != null) onChanged(BookmarkChange(bookmark, takenOff) { putBack(id, before, after) })
        }
    }

    /**
     * Runs when the reader asks for it, which may be long after this view model was cleared. `false` when the bookmark
     * was changed since, `null` when it could not be written.
     */
    private suspend fun putBack(
        id: Long,
        before: BookmarkPlacement,
        after: BookmarkPlacement?,
    ): Boolean? =
        writes.withLock {
            attemptOrNull({ bookmarkRepository.putBack(id, before, after) }) { e ->
                log.e(e) { "Could not put bookmark $id back" }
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
            bookmarkRepository.place(id, ayah, source)
            log.d { "Created bookmark $id on $ayah ${source.orEmpty()}" }
        }
    }

    private fun write(
        what: String,
        onDone: () -> Unit,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                writes.withLock { attemptOrNull(block) { e -> log.e(e) { "Could not $what for $ayah" } } }
            }
            // A cleared view model's sheet is gone already, or shows another ayah: nothing is left to close.
            if (isActive) onDone()
        }
    }

    private companion object {
        /**
         * One bookmark write at a time across every ayah, in the order of the taps, so a toggle decides from what the
         * one before it committed. Shared, not one per view model: the word panel keeps a view model per ayah, and a
         * write still running on one ayah must not land after a newer tap on the next ayah has moved the bookmark.
         */
        val writes = Mutex()
    }
}
