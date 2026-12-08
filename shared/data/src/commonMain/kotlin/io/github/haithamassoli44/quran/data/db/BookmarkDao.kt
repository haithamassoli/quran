package io.github.haithamassoli44.quran.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface BookmarkDao {
    /** Newest first; bookmarks created in the same millisecond are in mushaf order. */
    @Query("SELECT * FROM bookmarks ORDER BY created_at DESC, surah ASC, ayah ASC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE surah = :surah AND ayah = :ayah)")
    fun observeExists(
        surah: Int,
        ayah: Int,
    ): Flow<Boolean>

    /** Keeps the existing row, and so its creation time, when the ayah is bookmarked already. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(bookmark: BookmarkEntity)

    /** Returns the number of deleted rows: 1 when the ayah was bookmarked, 0 otherwise. */
    @Query("DELETE FROM bookmarks WHERE surah = :surah AND ayah = :ayah")
    suspend fun delete(
        surah: Int,
        ayah: Int,
    ): Int
}
