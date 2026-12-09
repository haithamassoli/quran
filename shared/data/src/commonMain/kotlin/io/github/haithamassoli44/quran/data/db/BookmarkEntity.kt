package io.github.haithamassoli44.quran.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** One row per bookmark; the ayah columns are all set while it is placed and all `null` otherwise. */
@Entity(tableName = "bookmarks")
internal data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The name the reader gave it; `null` names it after its colour. */
    val name: String? = null,
    /** [io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.storageId]. */
    val color: String,
    val surah: Int? = null,
    val ayah: Int? = null,
    /** When the bookmark was placed on this ayah, in milliseconds since the Unix epoch. */
    @ColumnInfo(name = "placed_at") val placedAt: Long? = null,
)
