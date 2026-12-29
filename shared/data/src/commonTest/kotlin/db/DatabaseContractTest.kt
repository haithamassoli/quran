package com.haithamassoli.aywabayan.data.db

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.bookmarks.RoomBookmarkRepository
import com.haithamassoli.aywabayan.data.bookmarks.TestClock
import com.haithamassoli.aywabayan.data.di.DEVICE_SETTINGS
import com.haithamassoli.aywabayan.data.di.dataModule
import com.haithamassoli.aywabayan.data.history.BegunSession
import com.haithamassoli.aywabayan.data.history.ReadingHistoryRepository
import com.haithamassoli.aywabayan.data.history.ReadingSession
import com.haithamassoli.aywabayan.data.history.RoomReadingHistoryRepository
import com.haithamassoli.aywabayan.data.settings.InMemoryPreferencesDataStore
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Exercises the real Room database on the bundled SQLite driver.
 *
 * It is abstract because an in-memory database is created differently per platform; the JVM and iOS test
 * source sets subclass it. (The Android builder needs a `Context`, which host tests do not have.)
 */
abstract class DatabaseContractTest {
    internal abstract fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<AyWaBayanDatabase>

    private val database by lazy { inMemoryDatabaseBuilder().buildAyWaBayanDatabase() }
    private val dao by lazy { database.bookmarkDao() }

    @AfterTest
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun aNewDatabaseStartsWithTheFourColoursUnplaced() =
        runTest {
            assertEquals(
                listOf(
                    BookmarkEntity(1, null, "red"),
                    BookmarkEntity(2, null, "yellow"),
                    BookmarkEntity(3, null, "green"),
                    BookmarkEntity(4, null, "blue"),
                ),
                dao.observeAll().first(),
            )
        }

    @Test
    fun insertedBookmarksGetNewIdsEvenAfterADelete() =
        runTest {
            val first = dao.insert(BookmarkEntity(name = "للحفظ", color = "purple"))
            dao.delete(first)
            val second = dao.insert(BookmarkEntity(color = "orange"))

            assertEquals(5, first)
            assertEquals(6, second)
            assertEquals(listOf(1L, 2, 3, 4, 6), dao.observeAll().first().map { it.id })
        }

    @Test
    fun placeUnplaceAndEditChangeOnlyTheirColumns() =
        runTest {
            dao.place(2, surah = 18, ayah = 10, placedAt = 1_000, source = "saadi")
            dao.edit(2, name = "الكهف", color = "blue")
            assertEquals(BookmarkEntity(2, "الكهف", "blue", 18, 10, 1_000, "saadi"), dao.observeAll().first()[1])

            // Placed on the ayah itself, it no longer names the tafsir.
            dao.place(2, surah = 18, ayah = 10, placedAt = 2_000, source = null)
            assertEquals(BookmarkEntity(2, "الكهف", "blue", 18, 10, 2_000), dao.observeAll().first()[1])

            dao.unplace(2)
            assertEquals(BookmarkEntity(2, "الكهف", "blue"), dao.observeAll().first()[1])
        }

    @Test
    fun observeAllFollowsChanges() =
        runTest {
            dao.observeAll().test {
                assertEquals(4, awaitItem().size)
                dao.place(1, surah = 36, ayah = 1, placedAt = 1_000, source = null)
                assertEquals(36, awaitItem().first().surah)
                dao.delete(1)
                assertEquals(listOf(2L, 3, 4), awaitItem().map { it.id })
            }
        }

    @Test
    fun aTafsirKeepsItsOwnStarAndNoteApartFromItsAyah() =
        runTest {
            val saved = database.savedAyahDao()
            val ayahNote = SavedAyahEntity(2, 67, true, 10, 1_000, "الآية")
            val saadiNote = ayahNote.copy(note = "السعدي", source = "saadi")
            val kathirNote = ayahNote.copy(note = "ابن كثير", source = "ibn-kathir")
            val saadiStar = SavedAyahEntity(2, 67, false, 10, 2_000, null, "saadi")
            listOf(ayahNote, saadiNote, kathirNote, saadiStar).forEach { saved.save(it) }
            saved.save(saadiNote.copy(note = "السعدي، معدّلة", updatedAt = 3_000))

            assertEquals(listOf(ayahNote), saved.observeAyahs().first())
            assertEquals(listOf(ayahNote), saved.observe(2, 67, AYAH_SOURCE).first())
            assertEquals(
                setOf(saadiNote.copy(note = "السعدي، معدّلة", updatedAt = 3_000), saadiStar),
                saved.observe(2, 67, "saadi").first().toSet(),
            )
            assertEquals(3, saved.observeTafsirs(10).first().size)
            assertEquals(emptyList(), saved.observeTafsirs(11).first())

            saved.remove(2, 67, true, "saadi")
            assertEquals(listOf(saadiStar), saved.observe(2, 67, "saadi").first())
            assertEquals(listOf(ayahNote), saved.observe(2, 67, AYAH_SOURCE).first())
        }

    @Test
    fun repositoryWorksOnTheRealDatabase() =
        runTest {
            val clock = TestClock()
            val repository = RoomBookmarkRepository(dao, clock)

            repository.place(4, AyahKey(112, 1))
            clock.advanceBy(1.seconds)
            val id = repository.create("المراجعة", BookmarkColor.PURPLE)
            repository.place(id, AyahKey(2, 255))
            assertEquals(
                listOf(null, null, null, AyahKey(112, 1), AyahKey(2, 255)),
                repository.bookmarks.first().map { it.placement?.key },
            )

            repository.delete(1)
            repository.unplace(4)
            assertEquals(listOf(AyahKey(2, 255)), repository.bookmarks.first().mapNotNull { it.placement?.key })
        }

    @Test
    fun anUndoneMoveBringsBackTheFormerPlaceUnlessTheBookmarkHasMovedSince() =
        runTest {
            val clock = TestClock()
            val repository = RoomBookmarkRepository(dao, clock)

            suspend fun red() =
                repository.bookmarks
                    .first()
                    .first()
                    .placement
            val former = repository.place(1, AyahKey(2, 66), "saadi")
            assertEquals(former, red())
            clock.advanceBy(1.seconds)
            val moved = repository.place(1, AyahKey(3, 7))

            repository.putBack(1, before = former, after = moved)
            assertEquals(former, red(), "with its tafsir and its time")

            repository.unplace(1)
            repository.putBack(1, before = former, after = null)
            assertEquals(former, red(), "taken off, then back")

            clock.advanceBy(1.seconds)
            val newer = repository.place(1, AyahKey(18, 10))
            repository.putBack(1, before = former, after = moved)
            repository.putBack(1, before = former, after = null)
            assertEquals(newer, red(), "an undo of an older change")
            val sameInstant = repository.place(1, AyahKey(36, 1))
            repository.putBack(1, before = former, after = newer)
            assertEquals(sameInstant, red(), "a move in the same millisecond")
        }

    @Test
    fun historyCarriesOnTheSessionOfAPageInsteadOfListingItTwice() =
        runTest {
            val clock = TestClock()
            val history = RoomReadingHistoryRepository(database.readingSessionDao(), clock)

            val first = history.begin(272)
            assertTrue(first.created)
            assertTrue(history.moveTo(first.id, 273))
            clock.advanceBy(1.seconds)
            val second = history.begin(502)
            assertTrue(second.created)

            // Back to where the first session stopped: it is carried on and becomes the most recent.
            clock.advanceBy(1.seconds)
            assertEquals(BegunSession(first.id, created = false), history.begin(273))
            assertEquals(
                listOf(
                    ReadingSession(first.id, 272, 273, clock.now()),
                    ReadingSession(second.id, 502, 502, clock.now() - 1.seconds),
                ),
                history.sessions.first(),
            )

            history.delete(first.id)
            assertFalse(history.moveTo(first.id, 274))
            assertEquals(listOf(second.id), history.sessions.first().map { it.id })
        }

    @Test
    fun historyKeepsOnlyTheMostRecentSessions() =
        runTest {
            val clock = TestClock()
            val history = RoomReadingHistoryRepository(database.readingSessionDao(), clock)
            repeat(ReadingHistoryRepository.MAX_SESSIONS + 5) { index ->
                history.begin(index + 1)
                clock.advanceBy(1.seconds)
            }

            val pages = history.sessions.first().map { it.page }
            assertEquals(ReadingHistoryRepository.MAX_SESSIONS, pages.size)
            assertEquals(ReadingHistoryRepository.MAX_SESSIONS + 5, pages.first())
        }

    @Test
    fun dataModuleWiresTheRepositoriesTogether() =
        runTest {
            val koinApplication =
                koinApplication {
                    modules(
                        dataModule,
                        // Replaces the platform bindings, which would create files in the user's home.
                        module {
                            single<RoomDatabase.Builder<AyWaBayanDatabase>> { inMemoryDatabaseBuilder() }
                            single<DataStore<Preferences>> { InMemoryPreferencesDataStore() }
                            single<DataStore<Preferences>>(named(DEVICE_SETTINGS)) { InMemoryPreferencesDataStore() }
                        },
                    )
                }
            try {
                val bookmarks = koinApplication.koin.get<BookmarkRepository>()
                val settings = koinApplication.koin.get<SettingsRepository>()

                bookmarks.place(3, AyahKey(1, 1))
                settings.setThemeMode(ThemeMode.DARK)

                assertEquals(listOf(AyahKey(1, 1)), bookmarks.bookmarks.first().mapNotNull { it.placement?.key })
                assertEquals(ThemeMode.DARK, settings.themeMode.first())

                val history = koinApplication.koin.get<ReadingHistoryRepository>()
                history.begin(77)
                assertEquals(listOf(77), history.sessions.first().map { it.page })
            } finally {
                koinApplication.koin.get<AyWaBayanDatabase>().close()
                koinApplication.close()
            }
        }

    @Test
    fun bundledSqliteSupportsFts5() =
        runTest {
            val connection = BundledSQLiteDriver().open(":memory:")
            try {
                connection.execSQL("CREATE VIRTUAL TABLE notes USING fts5(body)")
                connection.execSQL("INSERT INTO notes(body) VALUES ('the opener'), ('the cow'), ('the cave')")

                assertEquals(
                    listOf("the cave"),
                    connection.queryStrings("SELECT body FROM notes WHERE notes MATCH 'cave'"),
                )
                assertEquals(3, connection.queryStrings("SELECT body FROM notes WHERE notes MATCH 'the'").size)
            } finally {
                connection.close()
            }
        }

    private suspend fun SQLiteConnection.queryStrings(sql: String): List<String> {
        val statement = prepare(sql)
        try {
            return buildList {
                while (statement.step()) add(statement.getText(0))
            }
        } finally {
            statement.close()
        }
    }
}
