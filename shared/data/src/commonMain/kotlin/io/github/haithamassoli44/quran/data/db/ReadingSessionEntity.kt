package io.github.haithamassoli44.quran.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** One row per reading session (see [io.github.haithamassoli44.quran.data.history.ReadingSession]). */
@Entity(tableName = "reading_sessions")
internal data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "start_page") val startPage: Int,
    val page: Int,
    /** When the reader was last on [page], in milliseconds since the Unix epoch. */
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
