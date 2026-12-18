package com.haithamassoli.aywabayan.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * A note and a star can coexist on an ayah and have independent timestamps. A tafsir has its own star and note,
 * apart from those of its ayah: [source] names it, and is empty for the ayah itself. Empty rather than `null`,
 * because it is part of the primary key, and SQLite lets two rows share a key whose column is `NULL`.
 */
@Entity(tableName = "saved_ayahs", primaryKeys = ["surah", "ayah", "source", "isNote"])
internal data class SavedAyahEntity(
    val surah: Int,
    val ayah: Int,
    val isNote: Boolean,
    val page: Int,
    val updatedAt: Long,
    val note: String?,
    /** A tafsir book's slug, `@irab` or `@nozool` (the ids of the tafsir mode's sources); empty for the ayah. */
    @ColumnInfo(defaultValue = "''") val source: String = AYAH_SOURCE,
)

/** [SavedAyahEntity.source] of a star or note on the ayah itself. */
internal const val AYAH_SOURCE = ""

@Dao
internal interface SavedAyahDao {
    @Query("SELECT * FROM saved_ayahs WHERE isNote = :notes ORDER BY updatedAt DESC, surah, ayah, source")
    fun observeAll(notes: Boolean): Flow<List<SavedAyahEntity>>

    /** The stars and notes of the ayahs themselves, which the mushaf page draws; not those of their tafsirs. */
    @Query("SELECT * FROM saved_ayahs WHERE source = ''")
    fun observeAyahs(): Flow<List<SavedAyahEntity>>

    /** The star and the note of one ayah ([source] empty) or of one of its tafsirs. */
    @Query("SELECT * FROM saved_ayahs WHERE surah = :surah AND ayah = :ayah AND source = :source")
    fun observe(
        surah: Int,
        ayah: Int,
        source: String,
    ): Flow<List<SavedAyahEntity>>

    /** The stars and notes of the tafsirs of the ayahs on [page], for the tafsir mode's cards. */
    @Query("SELECT * FROM saved_ayahs WHERE page = :page AND source != ''")
    fun observeTafsirs(page: Int): Flow<List<SavedAyahEntity>>

    @Upsert
    suspend fun save(entry: SavedAyahEntity)

    @Query("DELETE FROM saved_ayahs WHERE surah = :surah AND ayah = :ayah AND source = :source AND isNote = :isNote")
    suspend fun remove(
        surah: Int,
        ayah: Int,
        isNote: Boolean,
        source: String,
    )
}
