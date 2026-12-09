package io.github.haithamassoli44.quran.ui.bookmarks

import androidx.compose.runtime.Immutable
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.Bookmark
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import kotlin.time.Instant

/** Where a bookmark is placed: the ayah, its page (`null` when it cannot be read) and when. */
@Immutable
internal data class PlacedBookmark(
    val key: AyahKey,
    val page: Int?,
    val placedAt: Instant,
)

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
            placed = bookmark.placement?.let { PlacedBookmark(it.key, pageOf(it.key), it.placedAt) },
        )
    }

/**
 * The bookmark placed most recently, which the ayah sheet offers first, as the Ayah app does; the first bookmark
 * before any has been placed, and `null` when there are none.
 */
internal fun List<BookmarkSlot>.lastUsed(): BookmarkSlot? =
    mapNotNull { slot -> slot.placed?.let { slot to it.placedAt } }.maxByOrNull { it.second }?.first ?: firstOrNull()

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
