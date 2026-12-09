package io.github.haithamassoli44.quran.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.Bookmark
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkPlacement
import io.github.haithamassoli44.quran.data.bookmarks.RoomBookmarkRepository
import io.github.haithamassoli44.quran.data.history.RoomReadingHistoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** Opens database files written by earlier versions with the current schema. */
class MigrationTest {
    private val directory = createTempDirectory("quran-migration").toFile()
    private val file = File(directory, DATABASE_FILE_NAME)

    @AfterTest
    fun deleteFiles() {
        directory.deleteRecursively()
    }

    @Test
    fun version1StarsAreDroppedForTheDefaultBookmarks() =
        runTest {
            writeDatabase(version = 1, identityHash = "422f4c481b0183575098e44a6dede2d6") {
                execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (`surah` INTEGER NOT NULL, `ayah` INTEGER NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, PRIMARY KEY(`surah`, `ayah`))",
                )
                execSQL("INSERT INTO bookmarks VALUES (2, 255, 1000), (36, 1, 1000)")
            }

            withRepository { repository ->
                assertEquals(
                    listOf(BookmarkColor.RED, BookmarkColor.YELLOW, BookmarkColor.GREEN, BookmarkColor.BLUE),
                    repository.bookmarks.first().map { it.color },
                )
                assertEquals(emptyList(), repository.bookmarks.first().mapNotNull { it.placement })

                repository.place(2, AyahKey(2, 66))
                assertEquals(
                    AyahKey(2, 66),
                    repository.bookmarks
                        .first()[1]
                        .placement
                        ?.key,
                )
            }
        }

    @Test
    fun version2ColoursBecomeTheDefaultBookmarksWhereTheyWerePlaced() =
        runTest {
            writeDatabase(version = 2, identityHash = "f14eb2b2c13285a2ba5069d84b83217e") {
                execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (`color` TEXT NOT NULL, `surah` INTEGER NOT NULL, " +
                        "`ayah` INTEGER NOT NULL, `placed_at` INTEGER NOT NULL, PRIMARY KEY(`color`))",
                )
                execSQL("INSERT INTO bookmarks VALUES ('blue', 18, 10, 2000), ('red', 2, 255, 1000)")
            }

            withRepository { repository ->
                fun placed(
                    surah: Int,
                    ayah: Int,
                    at: Long,
                ) = BookmarkPlacement(AyahKey(surah, ayah), Instant.fromEpochMilliseconds(at))
                assertEquals(
                    listOf(
                        Bookmark(1, null, BookmarkColor.RED, placed(2, 255, 1000)),
                        Bookmark(2, null, BookmarkColor.YELLOW, null),
                        Bookmark(3, null, BookmarkColor.GREEN, null),
                        Bookmark(4, null, BookmarkColor.BLUE, placed(18, 10, 2000)),
                    ),
                    repository.bookmarks.first(),
                )

                // New bookmarks continue after the migrated ones.
                assertEquals(5, repository.create("المراجعة", BookmarkColor.ORANGE))
            }
        }

    @Test
    fun version3KeepsTheBookmarksAndStartsAnEmptyHistory() =
        runTest {
            writeDatabase(version = 3, identityHash = "079aa1274f96019a81832f1b012e628d") {
                execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT, `color` TEXT NOT NULL, `surah` INTEGER, `ayah` INTEGER, `placed_at` INTEGER)",
                )
                execSQL(
                    "INSERT INTO bookmarks VALUES (1, 'الحفظ', 'red', 2, 255, 1000), " +
                        "(2, NULL, 'blue', NULL, NULL, NULL)",
                )
            }

            withDatabase { database ->
                assertEquals(
                    listOf(
                        Bookmark(
                            1,
                            "الحفظ",
                            BookmarkColor.RED,
                            BookmarkPlacement(AyahKey(2, 255), Instant.fromEpochMilliseconds(1000)),
                        ),
                        Bookmark(2, null, BookmarkColor.BLUE, null),
                    ),
                    RoomBookmarkRepository(database.bookmarkDao()).bookmarks.first(),
                )

                val history = RoomReadingHistoryRepository(database.readingSessionDao())
                assertEquals(emptyList(), history.sessions.first())
                history.begin(42)
                assertEquals(listOf(42), history.sessions.first().map { it.page })
            }
        }

    /** Opens [file] with Room, which validates the migrated tables against the current schema. */
    private suspend fun withRepository(block: suspend (RoomBookmarkRepository) -> Unit) =
        withDatabase { block(RoomBookmarkRepository(it.bookmarkDao())) }

    private suspend fun withDatabase(block: suspend (QuranDatabase) -> Unit) {
        val database = Room.databaseBuilder<QuranDatabase>(name = file.absolutePath).buildQuranDatabase()
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    /** The file exactly as [version] of the app left it (schemas/…QuranDatabase/<version>.json). */
    private fun writeDatabase(
        version: Int,
        identityHash: String,
        tables: androidx.sqlite.SQLiteConnection.() -> Unit,
    ) {
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.tables()
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            )
            connection.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$identityHash')",
            )
            connection.execSQL("PRAGMA user_version = $version")
        } finally {
            connection.close()
        }
    }
}
