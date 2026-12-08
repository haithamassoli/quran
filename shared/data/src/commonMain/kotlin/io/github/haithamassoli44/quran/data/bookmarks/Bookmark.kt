package io.github.haithamassoli44.quran.data.bookmarks

import io.github.haithamassoli44.quran.core.AyahKey
import kotlin.time.Instant

/** An ayah the reader saved, and when. */
data class Bookmark(
    val key: AyahKey,
    val createdAt: Instant,
)
