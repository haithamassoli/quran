package io.github.haithamassoli44.quran.data.bookmarks

import io.github.haithamassoli44.quran.core.AyahKey
import kotlin.time.Instant

/** The bookmark of [color], placed on the ayah [key] at [placedAt]. */
data class Bookmark(
    val color: BookmarkColor,
    val key: AyahKey,
    val placedAt: Instant,
)
