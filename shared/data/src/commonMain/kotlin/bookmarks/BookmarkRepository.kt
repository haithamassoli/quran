package com.haithamassoli.aywabayan.data.bookmarks

import com.haithamassoli.aywabayan.core.AyahKey
import kotlinx.coroutines.flow.Flow

/**
 * The reader's bookmarks (الفواصل), persisted on the device. Each bookmark marks at most one ayah; placing it
 * on another moves it there. A new install starts with one bookmark per colour from red to blue.
 */
interface BookmarkRepository {
    /** Every bookmark, placed or not, oldest first. Emits again whenever one changes. */
    val bookmarks: Flow<List<Bookmark>>

    /**
     * Places the bookmark [id] on [key], or on its tafsir [source], moving it from the ayah or tafsir it marked
     * before, if any.
     */
    suspend fun place(
        id: Long,
        key: AyahKey,
        source: String? = null,
    )

    /** Takes the bookmark [id] off its ayah; the bookmark itself stays. */
    suspend fun unplace(id: Long)

    /** Adds an unplaced bookmark and returns its id. A blank [name] names it after its colour. */
    suspend fun create(
        name: String?,
        color: BookmarkColor,
    ): Long

    /** Renames and recolours the bookmark [id]. A blank [name] names it after its colour. */
    suspend fun edit(
        id: Long,
        name: String?,
        color: BookmarkColor,
    )

    /** Deletes the bookmark [id]. */
    suspend fun delete(id: Long)
}
