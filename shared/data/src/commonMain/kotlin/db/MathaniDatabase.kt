package com.haithamassoli.mathani.data.db

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal const val DATABASE_FILE_NAME = "mathani.db"

@Database(entities = [BookmarkEntity::class, ReadingSessionEntity::class], version = 4, exportSchema = true)
@ConstructedBy(MathaniDatabaseConstructor::class)
internal abstract class MathaniDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao

    abstract fun readingSessionDao(): ReadingSessionDao
}

// The Room compiler generates the `actual` object for every target.
@Suppress("KotlinNoActualForExpect")
internal expect object MathaniDatabaseConstructor : RoomDatabaseConstructor<MathaniDatabase> {
    override fun initialize(): MathaniDatabase
}

/**
 * Finishes a platform-specific builder the same way on every platform: with the SQLite that is bundled
 * with the app (identical version and FTS5 support everywhere) rather than the one of the operating system.
 */
internal fun RoomDatabase.Builder<MathaniDatabase>.buildMathaniDatabase(): MathaniDatabase =
    setDriver(BundledSQLiteDriver())
        .addMigrations(*QURAN_DATABASE_MIGRATIONS)
        .addCallback(DefaultBookmarksCallback)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
