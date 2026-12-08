package io.github.haithamassoli44.quran.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity

@Entity(tableName = "bookmarks", primaryKeys = ["surah", "ayah"])
internal data class BookmarkEntity(
    val surah: Int,
    val ayah: Int,
    /** Milliseconds since the Unix epoch. */
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
