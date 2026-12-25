package com.haithamassoli.aywabayan.data.bookmarks

/**
 * The colours a bookmark (فاصل) can take, in the order the colour picker lists them. The first four are the
 * bookmarks every new install starts with, as in the Ayah app.
 *
 * [storageId] is what the database stores; it never changes, so the entries can be renamed or reordered.
 */
enum class BookmarkColor(
    val storageId: String,
) {
    RED("red"),
    YELLOW("yellow"),
    GREEN("green"),
    BLUE("blue"),
    ORANGE("orange"),
    PURPLE("purple"),
    ;

    companion object {
        /** The colour stored as [id], or `null` for an id this version does not know. */
        fun fromStorageId(id: String): BookmarkColor? = entries.firstOrNull { it.storageId == id }
    }
}

/** What a new install starts with, as the database's own SQL has it (`DefaultBookmarksCallback`). */
internal val DEFAULT_BOOKMARKS =
    listOf(BookmarkColor.RED, BookmarkColor.YELLOW, BookmarkColor.GREEN, BookmarkColor.BLUE)
