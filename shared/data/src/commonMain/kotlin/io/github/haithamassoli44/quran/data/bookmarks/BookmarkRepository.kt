package io.github.haithamassoli44.quran.data.bookmarks

import io.github.haithamassoli44.quran.core.AyahKey
import kotlinx.coroutines.flow.Flow

/** The reader's bookmarks (الفواصل), persisted on the device: at most one ayah per [BookmarkColor]. */
interface BookmarkRepository {
    /**
     * The placed bookmarks in [BookmarkColor] order; a colour that marks no ayah is absent. Emits again whenever
     * a bookmark is placed, moved or removed.
     */
    val bookmarks: Flow<List<Bookmark>>

    /** Places the bookmark of [color] on [key], moving it from the ayah it marked before, if any. */
    suspend fun place(
        color: BookmarkColor,
        key: AyahKey,
    )

    /** Removes the bookmark of [color]. Does nothing when it marks no ayah. */
    suspend fun remove(color: BookmarkColor)
}
