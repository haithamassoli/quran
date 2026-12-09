package io.github.haithamassoli44.quran.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ReadingSessionDao {
    /** Most recently read first; sessions updated in the same millisecond, newest row first. */
    @Query("SELECT * FROM reading_sessions ORDER BY updated_at DESC, id DESC")
    fun observeAll(): Flow<List<ReadingSessionEntity>>

    /** The id of the session most recently on [page], or `null` when none is. */
    @Query("SELECT id FROM reading_sessions WHERE page = :page ORDER BY updated_at DESC, id DESC LIMIT 1")
    suspend fun findOnPage(page: Int): Long?

    /** Returns the id of the new row. */
    @Insert
    suspend fun insert(session: ReadingSessionEntity): Long

    /** Returns the number of updated rows: 1 when the session exists, 0 otherwise. */
    @Query("UPDATE reading_sessions SET page = :page, updated_at = :updatedAt WHERE id = :id")
    suspend fun moveTo(
        id: Long,
        page: Int,
        updatedAt: Long,
    ): Int

    @Query("DELETE FROM reading_sessions WHERE id = :id")
    suspend fun delete(id: Long)

    /** Deletes every session but the [keep] most recently read. */
    @Query(
        "DELETE FROM reading_sessions WHERE id NOT IN " +
            "(SELECT id FROM reading_sessions ORDER BY updated_at DESC, id DESC LIMIT :keep)",
    )
    suspend fun deleteAllBut(keep: Int)
}
