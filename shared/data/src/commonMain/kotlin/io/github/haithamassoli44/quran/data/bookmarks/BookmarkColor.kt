package io.github.haithamassoli44.quran.data.bookmarks

/**
 * The colours of the bookmarks (الفواصل), in the order the app lists them. Each colour marks at most one ayah,
 * as in the Ayah app: placing a colour on an ayah moves it there.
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
    ;

    companion object {
        /** The colour stored as [id], or `null` for an id this version does not know. */
        fun fromStorageId(id: String): BookmarkColor? = entries.firstOrNull { it.storageId == id }
    }
}
