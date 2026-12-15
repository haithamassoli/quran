package com.haithamassoli.aywabayan.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/** A note and a star can coexist on an ayah and have independent timestamps. */
@Entity(tableName = "saved_ayahs", primaryKeys = ["surah", "ayah", "isNote"])
internal data class SavedAyahEntity(
    val surah: Int,
    val ayah: Int,
    val isNote: Boolean,
    val page: Int,
    val updatedAt: Long,
    val note: String?,
)

@Dao
internal interface SavedAyahDao {
    @Query("SELECT * FROM saved_ayahs WHERE isNote = :notes ORDER BY updatedAt DESC, surah, ayah")
    fun observeAll(notes: Boolean): Flow<List<SavedAyahEntity>>

    @Query("SELECT * FROM saved_ayahs")
    fun observeEverything(): Flow<List<SavedAyahEntity>>

    @Query("SELECT * FROM saved_ayahs WHERE surah = :surah AND ayah = :ayah")
    fun observe(
        surah: Int,
        ayah: Int,
    ): Flow<List<SavedAyahEntity>>

    @Upsert
    suspend fun save(entry: SavedAyahEntity)

    @Query("DELETE FROM saved_ayahs WHERE surah = :surah AND ayah = :ayah AND isNote = :isNote")
    suspend fun remove(
        surah: Int,
        ayah: Int,
        isNote: Boolean,
    )
}
