package io.github.haithamassoli44.quran.ui.bookmarks

import androidx.compose.runtime.Immutable
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.Bookmark
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import kotlin.time.Instant

/** Where a bookmark colour is placed: the ayah, its page (`null` when it cannot be read) and when. */
@Immutable
internal data class PlacedBookmark(
    val key: AyahKey,
    val page: Int?,
    val placedAt: Instant,
)

/** One row of a bookmark list: a colour, and the ayah it marks or `null` when it marks none. */
@Immutable
internal data class BookmarkSlot(
    val color: BookmarkColor,
    val placed: PlacedBookmark?,
)

/**
 * Every [BookmarkColor] in order, each with the ayah of [bookmarks] it marks, if any. [pageOf] looks up the page
 * of an ayah for the row subtitle; it returns `null` (and the row shows no page) when that fails.
 */
internal suspend fun bookmarkSlots(
    bookmarks: List<Bookmark>,
    pageOf: suspend (AyahKey) -> Int?,
): List<BookmarkSlot> {
    val byColor = bookmarks.associateBy { it.color }
    return BookmarkColor.entries.map { color ->
        BookmarkSlot(
            color = color,
            placed = byColor[color]?.let { PlacedBookmark(it.key, pageOf(it.key), it.placedAt) },
        )
    }
}

/**
 * The colour placed most recently, which the ayah sheet offers first, as the Ayah app does; red before any
 * bookmark has been placed.
 */
internal fun List<BookmarkSlot>.lastUsedColor(): BookmarkColor =
    mapNotNull { slot -> slot.placed?.let { slot.color to it.placedAt } }.maxByOrNull { it.second }?.first
        ?: BookmarkColor.entries.first()

/**
 * The colour each ayah is drawn with on the page. When two colours mark the same ayah, the one placed last wins:
 * it is the one the reader just chose.
 */
internal fun List<Bookmark>.colorByAyah(): Map<AyahKey, BookmarkColor> =
    sortedBy { it.placedAt }.associate { it.key to it.color }
