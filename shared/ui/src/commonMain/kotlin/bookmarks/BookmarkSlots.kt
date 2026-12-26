package com.haithamassoli.aywabayan.ui.bookmarks

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import kotlin.time.Instant

/**
 * Where a bookmark is placed: the ayah, its page (`null` when it cannot be read) and when, and the tafsir of the ayah
 * it marks ([source], as [com.haithamassoli.aywabayan.ui.study.tafsir.TafsirSource.id] names it) or `null` for the
 * ayah itself.
 */
@Immutable
internal data class PlacedBookmark(
    val key: AyahKey,
    val page: Int?,
    val placedAt: Instant,
    val source: String? = null,
) {
    /** Whether the bookmark marks the ayah [key] itself ([source] `null`) or that tafsir of it. */
    fun marks(
        key: AyahKey,
        source: String?,
    ): Boolean = this.key == key && this.source == source
}

/** One row of a bookmark list: the bookmark, and the ayah it marks or `null` when it marks none. */
@Immutable
internal data class BookmarkSlot(
    val id: Long,
    /** The reader's name for it; `null` names it after its [color]. */
    val name: String?,
    val color: BookmarkColor,
    val placed: PlacedBookmark?,
)

/**
 * A slot for each of [bookmarks], in order. [pageOf] looks up the page of an ayah for the row subtitle; it
 * returns `null` (and the row shows no page) when that fails.
 */
internal suspend fun bookmarkSlots(
    bookmarks: List<Bookmark>,
    pageOf: suspend (AyahKey) -> Int?,
): List<BookmarkSlot> =
    bookmarks.map { bookmark ->
        BookmarkSlot(
            id = bookmark.id,
            name = bookmark.name,
            color = bookmark.color,
            placed = bookmark.placement?.let { PlacedBookmark(it.key, pageOf(it.key), it.placedAt, it.source) },
        )
    }

/**
 * The bookmark placed most recently, which the ayah sheet offers first, as the Ayah app does; the first bookmark
 * before any has been placed, and `null` when there are none.
 */
internal fun List<BookmarkSlot>.lastUsed(): BookmarkSlot? =
    mapNotNull { slot -> slot.placed?.let { slot to it.placedAt } }.maxByOrNull { it.second }?.first ?: firstOrNull()

/**
 * The bookmark placed most recently, or `null` when none marks an ayah: what the bookmark's icon shortcut names and
 * opens, and of the ones on a tafsir the one its button shows. Unlike [lastUsed], never a bookmark that marks nothing.
 */
internal fun List<Bookmark>.lastPlaced(): Bookmark? =
    mapNotNull { bookmark -> bookmark.placement?.let { bookmark to it.placedAt } }.maxByOrNull { it.second }?.first

/** The colour a new bookmark starts with: the first one no bookmark has yet, or red when all are taken. */
internal fun List<BookmarkSlot>.unusedColor(): BookmarkColor =
    BookmarkColor.entries.firstOrNull { color -> none { it.color == color } } ?: BookmarkColor.entries.first()

/**
 * The colour each ayah is drawn with on the page. When two bookmarks mark the same ayah, the one placed last wins:
 * it is the one the reader just chose.
 */
internal fun List<Bookmark>.colorByAyah(): Map<AyahKey, BookmarkColor> =
    mapNotNull { bookmark -> bookmark.placement?.let { it to bookmark.color } }
        .sortedBy { (placement, _) -> placement.placedAt }
        .associate { (placement, color) -> placement.key to color }
