package com.haithamassoli.aywabayan.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

/**
 * The reader's tables read and replaced whole, for a backup (`backup/UserDataBackup.kt`). The repositories stamp
 * their own times and ids on every write; a restore must keep those of the file instead, so it has its own
 * queries. Called inside one write transaction, so the tables change together or not at all.
 */
@Dao
// TooManyFunctions is suppressed: each of the four tables needs its read, its clear and its insert.
@Suppress("TooManyFunctions")
internal interface BackupDao {
    @Query("SELECT * FROM bookmarks ORDER BY id")
    suspend fun bookmarks(): List<BookmarkEntity>

    @Query("SELECT * FROM saved_ayahs ORDER BY updatedAt DESC, surah, ayah, source, isNote")
    suspend fun saved(): List<SavedAyahEntity>

    @Query("SELECT * FROM tafsir_annotations ORDER BY updatedAt DESC, id")
    suspend fun annotations(): List<TafsirAnnotationEntity>

    /** Most recently read first, as the history lists them. */
    @Query("SELECT * FROM reading_sessions ORDER BY updated_at DESC, id DESC")
    suspend fun sessions(): List<ReadingSessionEntity>

    @Query("DELETE FROM bookmarks")
    suspend fun clearBookmarks()

    @Query("DELETE FROM saved_ayahs")
    suspend fun clearSaved()

    @Query("DELETE FROM tafsir_annotations")
    suspend fun clearAnnotations()

    @Query("DELETE FROM reading_sessions")
    suspend fun clearSessions()

    /** In list order: the new ids keep the order the bookmarks are listed in. */
    @Insert
    suspend fun insertBookmarks(rows: List<BookmarkEntity>)

    @Insert
    suspend fun insertSaved(rows: List<SavedAyahEntity>)

    @Insert
    suspend fun insertAnnotations(rows: List<TafsirAnnotationEntity>)

    /** Oldest first: among sessions of the same millisecond, the history lists the newest row first. */
    @Insert
    suspend fun insertSessions(rows: List<ReadingSessionEntity>)
}
