package io.github.haithamassoli44.quran.data.db

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.bookmarks.RoomBookmarkRepository
import io.github.haithamassoli44.quran.data.bookmarks.TestClock
import io.github.haithamassoli44.quran.data.di.dataModule
import io.github.haithamassoli44.quran.data.settings.InMemoryPreferencesDataStore
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
    internal abstract fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<QuranDatabase>

    private val database by lazy { inMemoryDatabaseBuilder().buildQuranDatabase() }
    private val dao by lazy { database.bookmarkDao() }

    @AfterTest
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertedBookmarksAreObservedNewestFirst() =
        runTest {
            dao.insert(BookmarkEntity(surah = 1, ayah = 1, createdAt = 1_000))
            dao.insert(BookmarkEntity(surah = 2, ayah = 255, createdAt = 3_000))
            dao.insert(BookmarkEntity(surah = 18, ayah = 10, createdAt = 2_000))

            assertEquals(
                listOf(2 to 255, 18 to 10, 1 to 1),
                dao.observeAll().first().map { it.surah to it.ayah },
            )
        }

    @Test
    fun bookmarksWithTheSameTimeAreInMushafOrder() =
        runTest {
            dao.insert(BookmarkEntity(surah = 3, ayah = 2, createdAt = 1_000))
            dao.insert(BookmarkEntity(surah = 2, ayah = 9, createdAt = 1_000))
            dao.insert(BookmarkEntity(surah = 2, ayah = 4, createdAt = 1_000))

            assertEquals(listOf(2 to 4, 2 to 9, 3 to 2), dao.observeAll().first().map { it.surah to it.ayah })
        }

    @Test
    fun insertIgnoresAnAyahThatIsBookmarkedAlready() =
        runTest {
            dao.insert(BookmarkEntity(surah = 2, ayah = 255, createdAt = 1_000))
            dao.insert(BookmarkEntity(surah = 2, ayah = 255, createdAt = 9_000))

            assertEquals(listOf(BookmarkEntity(2, 255, 1_000)), dao.observeAll().first())
        }

    @Test
    fun deleteReportsWhetherARowWasRemoved() =
        runTest {
            dao.insert(BookmarkEntity(surah = 2, ayah = 255, createdAt = 1_000))

            assertEquals(0, dao.delete(surah = 2, ayah = 254))
            assertEquals(1, dao.delete(surah = 2, ayah = 255))
            assertEquals(0, dao.delete(surah = 2, ayah = 255))
            assertEquals(emptyList(), dao.observeAll().first())
        }

    @Test
    fun observeExistsFollowsInsertsAndDeletes() =
        runTest {
            dao.observeExists(surah = 36, ayah = 1).test {
                assertFalse(awaitItem())
                dao.insert(BookmarkEntity(surah = 36, ayah = 1, createdAt = 1_000))
                assertTrue(awaitItem())
                dao.delete(surah = 36, ayah = 1)
                assertFalse(awaitItem())
            }
        }

    @Test
    fun repositoryWorksOnTheRealDatabase() =
        runTest {
            val clock = TestClock()
            val repository = RoomBookmarkRepository(dao, clock)

            assertTrue(repository.toggle(AyahKey(112, 1)))
            clock.advanceBy(1.seconds)
            assertTrue(repository.toggle(AyahKey(2, 255)))
            assertEquals(listOf(AyahKey(2, 255), AyahKey(112, 1)), repository.bookmarks.first().map { it.key })

            assertFalse(repository.toggle(AyahKey(112, 1)))
            assertFalse(repository.isBookmarked(AyahKey(112, 1)).first())
            assertEquals(listOf(AyahKey(2, 255)), repository.bookmarks.first().map { it.key })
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
                            single<RoomDatabase.Builder<QuranDatabase>> { inMemoryDatabaseBuilder() }
                            single<DataStore<Preferences>> { InMemoryPreferencesDataStore() }
                        },
                    )
                }
            try {
                val bookmarks = koinApplication.koin.get<BookmarkRepository>()
                val settings = koinApplication.koin.get<SettingsRepository>()

                bookmarks.add(AyahKey(1, 1))
                settings.setThemeMode(ThemeMode.SEPIA)

                assertEquals(listOf(AyahKey(1, 1)), bookmarks.bookmarks.first().map { it.key })
                assertEquals(ThemeMode.SEPIA, settings.themeMode.first())
            } finally {
                koinApplication.koin.get<QuranDatabase>().close()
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
