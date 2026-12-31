package com.haithamassoli.aywabayan.data.db

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal const val DATABASE_FILE_NAME = "aywabayan.db"

@Database(
    entities = [
        BookmarkEntity::class,
        ReadingSessionEntity::class,
        SavedAyahEntity::class,
        TafsirAnnotationEntity::class,
        SyncStateEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
@ConstructedBy(AyWaBayanDatabaseConstructor::class)
internal abstract class AyWaBayanDatabase : RoomDatabase() {
    abstract fun savedAyahDao(): SavedAyahDao

    abstract fun bookmarkDao(): BookmarkDao

    abstract fun readingSessionDao(): ReadingSessionDao

    abstract fun tafsirAnnotationDao(): TafsirAnnotationDao

    abstract fun backupDao(): BackupDao

    abstract fun syncDao(): SyncDao
}

// The Room compiler generates the `actual` object for every target.
@Suppress("KotlinNoActualForExpect")
internal expect object AyWaBayanDatabaseConstructor : RoomDatabaseConstructor<AyWaBayanDatabase> {
    override fun initialize(): AyWaBayanDatabase
}

/**
 * Finishes a platform-specific builder the same way on every platform: with the SQLite that is bundled
 * with the app (identical version and FTS5 support everywhere) rather than the one of the operating system.
 */
internal fun RoomDatabase.Builder<AyWaBayanDatabase>.buildAyWaBayanDatabase(): AyWaBayanDatabase =
    setDriver(BundledSQLiteDriver())
        .addMigrations(*QURAN_DATABASE_MIGRATIONS)
        .addCallback(DefaultBookmarksCallback)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
