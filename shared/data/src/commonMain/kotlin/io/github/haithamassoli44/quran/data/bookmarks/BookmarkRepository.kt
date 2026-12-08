package io.github.haithamassoli44.quran.data.bookmarks

import io.github.haithamassoli44.quran.core.AyahKey
import kotlinx.coroutines.flow.Flow

/** The reader's bookmarks, persisted on the device. */
interface BookmarkRepository {
    /** All bookmarks, newest first. Emits again whenever a bookmark is added or removed. */
    val bookmarks: Flow<List<Bookmark>>

    /** Whether [key] is bookmarked. Emits again whenever that changes. */
    fun isBookmarked(key: AyahKey): Flow<Boolean>

    /** Bookmarks [key]. Does nothing when it is bookmarked already. */
    suspend fun add(key: AyahKey)

    /** Removes the bookmark on [key]. Does nothing when there is none. */
    suspend fun remove(key: AyahKey)

    /** Removes the bookmark on [key] if there is one, adds it otherwise. Returns whether [key] is bookmarked now. */
    suspend fun toggle(key: AyahKey): Boolean
}
