package io.github.haithamassoli44.quran.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface BookmarkDao {
    /** Every placed bookmark, in no particular order (the repository sorts by colour). */
    @Query("SELECT * FROM bookmarks")
    fun observeAll(): Flow<List<BookmarkEntity>>

    /** Places the bookmark, replacing the row of the same colour: the bookmark moves to the new ayah. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity)

    /** Returns the number of deleted rows: 1 when the colour was placed, 0 otherwise. */
    @Query("DELETE FROM bookmarks WHERE color = :color")
    suspend fun delete(color: String): Int
}
