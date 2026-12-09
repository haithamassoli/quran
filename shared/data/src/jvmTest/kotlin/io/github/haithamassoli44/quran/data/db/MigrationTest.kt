package io.github.haithamassoli44.quran.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.RoomBookmarkRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Opens a database file written by version 1 (starred ayahs) with the current schema. */
class MigrationTest {
    private val directory = createTempDirectory("quran-migration").toFile()
    private val file = File(directory, DATABASE_FILE_NAME)

    @AfterTest
    fun deleteFiles() {
        directory.deleteRecursively()
    }

    @Test
    fun version1StarsAreDroppedAndTheColouredBookmarksWork() =
        runTest {
            writeVersion1Database(stars = listOf(2 to 255, 36 to 1))

            // Room validates the migrated tables against the version 2 schema when it opens the file.
            val database = Room.databaseBuilder<QuranDatabase>(name = file.absolutePath).buildQuranDatabase()
            try {
                val repository = RoomBookmarkRepository(database.bookmarkDao())
                assertEquals(emptyList(), repository.bookmarks.first())

                repository.place(BookmarkColor.YELLOW, AyahKey(2, 66))
                assertEquals(listOf(AyahKey(2, 66)), repository.bookmarks.first().map { it.key })
            } finally {
                database.close()
            }
        }

    /** The file exactly as version 1 of the app left it (schemas/…QuranDatabase/1.json). */
    private fun writeVersion1Database(stars: List<Pair<Int, Int>>) {
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `bookmarks` (`surah` INTEGER NOT NULL, `ayah` INTEGER NOT NULL, " +
                    "`created_at` INTEGER NOT NULL, PRIMARY KEY(`surah`, `ayah`))",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            )
            connection.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                    "VALUES(42, '422f4c481b0183575098e44a6dede2d6')",
            )
            stars.forEach { (surah, ayah) ->
                connection.execSQL("INSERT INTO bookmarks VALUES ($surah, $ayah, 1000)")
            }
            connection.execSQL("PRAGMA user_version = 1")
        } finally {
            connection.close()
        }
    }
}
