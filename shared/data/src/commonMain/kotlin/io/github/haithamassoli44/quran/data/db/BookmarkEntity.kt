package io.github.haithamassoli44.quran.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** One row per placed bookmark colour: the colour is the key, so a colour marks one ayah at most. */
@Entity(tableName = "bookmarks")
internal data class BookmarkEntity(
    /** [io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.storageId]. */
    @PrimaryKey val color: String,
    val surah: Int,
    val ayah: Int,
    /** When the bookmark was placed on this ayah, in milliseconds since the Unix epoch. */
    @ColumnInfo(name = "placed_at") val placedAt: Long,
)
