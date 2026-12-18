package com.haithamassoli.aywabayan.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkPlacement
import com.haithamassoli.aywabayan.data.bookmarks.RoomBookmarkRepository
import com.haithamassoli.aywabayan.data.history.RoomReadingHistoryRepository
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

    @Test
    fun version4RetainsHistoryAndKeepsStarsIndependentOfNoteEdits() =
        runTest {
            writeDatabase(version = 4, identityHash = "953e046058ea9db5efbbd4ba4f0f04f2") {
                execSQL(
                    "CREATE TABLE bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT, color TEXT NOT NULL, surah INTEGER, ayah INTEGER, placed_at INTEGER)",
                )
                execSQL(
                    "CREATE TABLE reading_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "start_page INTEGER NOT NULL, page INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
                )
                execSQL("INSERT INTO reading_sessions VALUES (1, 1, 42, 1000)")
            }
            val star = SavedAyahEntity(2, 1, false, 2, 1000, null)
            val note = star.copy(isNote = true, note = "first")
            withDatabase { database ->
                val dao = database.savedAyahDao()
                assertEquals(emptyList(), dao.observe(2, 1, AYAH_SOURCE).first())
                dao.save(star)
                dao.save(note)
                dao.save(note.copy(note = "edited", updatedAt = 2000))
            }
            withDatabase { database ->
                val dao = database.savedAyahDao()
                val history = RoomReadingHistoryRepository(database.readingSessionDao())
                assertEquals(listOf(42), history.sessions.first().map { it.page })
                assertEquals(
                    "edited",
                    dao
                        .observeAll(true)
                        .first()
                        .single()
                        .note,
                )
                dao.remove(2, 1, true, AYAH_SOURCE)
                assertEquals(listOf(star), dao.observe(2, 1, AYAH_SOURCE).first())
                dao.remove(2, 1, false, AYAH_SOURCE)
                assertEquals(emptyList(), dao.observeAll(false).first())
            }
        }

    @Test
    fun version5KeepsStarsNotesAndPlacementsAsTheAyahsOwn() =
        runTest {
            writeDatabase(version = 5, identityHash = "832b914b05ddd2767cb2496625f5b71b") {
                execSQL(
                    "CREATE TABLE bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT, color TEXT NOT NULL, surah INTEGER, ayah INTEGER, placed_at INTEGER)",
                )
                execSQL(
                    "CREATE TABLE reading_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "start_page INTEGER NOT NULL, page INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
                )
                execSQL(
                    "CREATE TABLE saved_ayahs (surah INTEGER NOT NULL, ayah INTEGER NOT NULL, " +
                        "isNote INTEGER NOT NULL, page INTEGER NOT NULL, updatedAt INTEGER NOT NULL, " +
                        "note TEXT, PRIMARY KEY(surah, ayah, isNote))",
                )
                execSQL(
                    "INSERT INTO bookmarks VALUES (1, 'الحفظ', 'red', 2, 67, 1000), (2, NULL, 'blue', NULL, NULL, NULL)",
                )
                execSQL("INSERT INTO reading_sessions VALUES (1, 1, 42, 1000)")
                execSQL("INSERT INTO saved_ayahs VALUES (2, 67, 0, 10, 1000, NULL), (2, 67, 1, 10, 2000, 'تدبّر')")
            }
            withDatabase { database ->
                val bookmarks = RoomBookmarkRepository(database.bookmarkDao())
                assertEquals(
                    BookmarkPlacement(AyahKey(2, 67), Instant.fromEpochMilliseconds(1000)),
                    bookmarks.bookmarks.first()[0].placement,
                )
                val dao = database.savedAyahDao()
                val star = SavedAyahEntity(2, 67, false, 10, 1000, null)
                val note = SavedAyahEntity(2, 67, true, 10, 2000, "تدبّر")
                assertEquals(setOf(star, note), dao.observeAyahs().first().toSet())
                assertEquals(emptyList(), dao.observeTafsirs(10).first())

                // The ayah and its tafsir now keep a star and a note each.
                val tafsirNote = note.copy(note = "عند السعدي", source = "saadi")
                dao.save(tafsirNote)
                dao.save(star.copy(source = "saadi"))
                assertEquals(setOf(star, note), dao.observeAyahs().first().toSet())
                assertEquals(listOf(tafsirNote), dao.observeAll(true).first().filter { it.source == "saadi" })
                bookmarks.place(2, AyahKey(2, 67), "saadi")
                assertEquals(
                    "saadi",
                    bookmarks.bookmarks
                        .first()[1]
                        .placement
                        ?.source,
                )
                assertEquals(
                    listOf(42),
                    RoomReadingHistoryRepository(database.readingSessionDao()).sessions.first().map { it.page },
                )
            }
        }

    @Test
    fun version6KeepsEveryMarkAndStartsWithoutAnnotations() =
        runTest {
            writeDatabase(version = 6, identityHash = "1c6ba672ff563c67fea241b3e47c2466") {
                execSQL(
                    "CREATE TABLE bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT, " +
                        "color TEXT NOT NULL, surah INTEGER, ayah INTEGER, placed_at INTEGER, source TEXT)",
                )
                execSQL(
                    "CREATE TABLE reading_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "start_page INTEGER NOT NULL, page INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
                )
                execSQL(
                    "CREATE TABLE saved_ayahs (surah INTEGER NOT NULL, ayah INTEGER NOT NULL, " +
                        "isNote INTEGER NOT NULL, page INTEGER NOT NULL, updatedAt INTEGER NOT NULL, " +
                        "note TEXT, source TEXT NOT NULL DEFAULT '', PRIMARY KEY(surah, ayah, source, isNote))",
                )
                execSQL("INSERT INTO bookmarks VALUES (1, NULL, 'red', 2, 67, 1000, 'saadi')")
                execSQL("INSERT INTO saved_ayahs VALUES (2, 67, 1, 10, 2000, 'عند السعدي', 'saadi')")
            }
            withDatabase { database ->
                val note = SavedAyahEntity(2, 67, true, 10, 2000, "عند السعدي", "saadi")
                assertEquals(listOf(note), database.savedAyahDao().observeAll(true).first())
                assertEquals(
                    "saadi",
                    database
                        .bookmarkDao()
                        .observeAll()
                        .first()[0]
                        .source,
                )
                val annotations = database.tafsirAnnotationDao()
                assertEquals(emptyList(), annotations.observeAll().first())
                val highlight =
                    TafsirAnnotationEntity(
                        "a",
                        2,
                        67,
                        10,
                        "saadi",
                        3,
                        1,
                        "أي: ننزهك.",
                        "أي:ننزهك.",
                        "",
                        "",
                        "benefit",
                        null,
                        5,
                        5,
                    )
                annotations.save(highlight)
                assertEquals(listOf(highlight), annotations.observePage(10).first())
            }
        }

    /** Opens [file] with Room, which validates the migrated tables against the current schema. */
    private suspend fun withRepository(block: suspend (RoomBookmarkRepository) -> Unit) =
        withDatabase { block(RoomBookmarkRepository(it.bookmarkDao())) }

    private suspend fun withDatabase(block: suspend (AyWaBayanDatabase) -> Unit) {
        val database = Room.databaseBuilder<AyWaBayanDatabase>(name = file.absolutePath).buildAyWaBayanDatabase()
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    /** The file exactly as [version] of the app left it (schemas/…AyWaBayanDatabase/<version>.json). */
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
