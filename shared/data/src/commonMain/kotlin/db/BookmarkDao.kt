package com.haithamassoli.aywabayan.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface BookmarkDao {
    /** Every bookmark, oldest first. */
    @Query("SELECT * FROM bookmarks ORDER BY id")
    fun observeAll(): Flow<List<BookmarkEntity>>

    /** Returns the id of the new row. */
    @Insert
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query(
        "UPDATE bookmarks SET surah = :surah, ayah = :ayah, placed_at = :placedAt, source = :source WHERE id = :id",
    )
    suspend fun place(
        id: Long,
        surah: Int,
        ayah: Int,
        placedAt: Long,
        source: String?,
    )

    @Query("UPDATE bookmarks SET surah = NULL, ayah = NULL, placed_at = NULL, source = NULL WHERE id = :id")
    suspend fun unplace(id: Long)

    /**
     * Gives the bookmark a former place, or none, while it is still where [placedAtNow] and the others put it (`null` for none). One
     * statement, so that nothing moves the bookmark between the check and the write. Returns how many it changed.
     */
    @Query(
        "UPDATE bookmarks SET surah = :surah, ayah = :ayah, placed_at = :placedAt, source = :source " +
            "WHERE id = :id AND placed_at IS :placedAtNow AND surah IS :surahNow AND ayah IS :ayahNow " +
            "AND source IS :sourceNow",
    )
    suspend fun putBack(
        id: Long,
        surah: Int?,
        ayah: Int?,
        placedAt: Long?,
        source: String?,
        surahNow: Int?,
        ayahNow: Int?,
        placedAtNow: Long?,
        sourceNow: String?,
    ): Int

    @Query("UPDATE bookmarks SET name = :name, color = :color WHERE id = :id")
    suspend fun edit(
        id: Long,
        name: String?,
        color: String,
    )

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun delete(id: Long)
}
