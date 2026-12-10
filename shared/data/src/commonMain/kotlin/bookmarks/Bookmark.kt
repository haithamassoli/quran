package com.haithamassoli.aywabayan.data.bookmarks

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.time.Instant

/**
 * A bookmark (فاصل): its [name] (`null` names it after its [color], «الأحمر»), its colour, and the ayah it marks,
 * if it is placed.
 */
data class Bookmark(
    val id: Long,
    val name: String?,
    val color: BookmarkColor,
    val placement: BookmarkPlacement?,
)

/** The ayah [key] a bookmark marks since [placedAt]. */
data class BookmarkPlacement(
    val key: AyahKey,
    val placedAt: Instant,
)
