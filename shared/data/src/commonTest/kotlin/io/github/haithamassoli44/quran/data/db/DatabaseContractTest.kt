package io.github.haithamassoli44.quran.data.db

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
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
    fun upsertReplacesTheRowOfTheSameColour() =
        runTest {
            dao.upsert(BookmarkEntity(color = "red", surah = 1, ayah = 1, placedAt = 1_000))
            dao.upsert(BookmarkEntity(color = "blue", surah = 18, ayah = 10, placedAt = 2_000))
            dao.upsert(BookmarkEntity(color = "red", surah = 2, ayah = 255, placedAt = 3_000))

            assertEquals(
                setOf(BookmarkEntity("red", 2, 255, 3_000), BookmarkEntity("blue", 18, 10, 2_000)),
                dao.observeAll().first().toSet(),
            )
        }

    @Test
    fun deleteReportsWhetherARowWasRemoved() =
        runTest {
            dao.upsert(BookmarkEntity(color = "green", surah = 2, ayah = 255, placedAt = 1_000))

            assertEquals(0, dao.delete("red"))
            assertEquals(1, dao.delete("green"))
            assertEquals(0, dao.delete("green"))
            assertEquals(emptyList(), dao.observeAll().first())
        }

    @Test
    fun observeAllFollowsChanges() =
        runTest {
            dao.observeAll().test {
                assertEquals(emptyList(), awaitItem())
                dao.upsert(BookmarkEntity(color = "yellow", surah = 36, ayah = 1, placedAt = 1_000))
                assertEquals(listOf(BookmarkEntity("yellow", 36, 1, 1_000)), awaitItem())
                dao.delete("yellow")
                assertEquals(emptyList(), awaitItem())
            }
        }

    @Test
    fun repositoryWorksOnTheRealDatabase() =
        runTest {
            val clock = TestClock()
            val repository = RoomBookmarkRepository(dao, clock)

            repository.place(BookmarkColor.BLUE, AyahKey(112, 1))
            clock.advanceBy(1.seconds)
            repository.place(BookmarkColor.RED, AyahKey(2, 255))
            repository.place(BookmarkColor.BLUE, AyahKey(36, 1))
            assertEquals(
                listOf(BookmarkColor.RED to AyahKey(2, 255), BookmarkColor.BLUE to AyahKey(36, 1)),
                repository.bookmarks.first().map { it.color to it.key },
            )

            repository.remove(BookmarkColor.RED)
            assertEquals(listOf(AyahKey(36, 1)), repository.bookmarks.first().map { it.key })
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

                bookmarks.place(BookmarkColor.GREEN, AyahKey(1, 1))
                settings.setThemeMode(ThemeMode.DARK)

                assertEquals(listOf(AyahKey(1, 1)), bookmarks.bookmarks.first().map { it.key })
                assertEquals(ThemeMode.DARK, settings.themeMode.first())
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
