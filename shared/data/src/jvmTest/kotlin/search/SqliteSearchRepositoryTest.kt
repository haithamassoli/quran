package com.haithamassoli.aywabayan.data.search

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.data.sqlite.FixtureDatabases
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.coreFixtureRows
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SqliteSearchRepositoryTest {
    private val file = FixtureDatabases.create("core.sql", coreFixtureRows)
    private val database = ReadOnlyDatabase { file.path }
    private val repository = SqliteSearchRepository(core = database, coreSearch = database)

    @AfterTest
    fun closeDatabase() = runBlocking<Unit> { database.close() }

    @Test
    fun looksUpOneAyahWithBothTextsOrNullWhenMissing() =
        runTest {
            val key = AyahKey(2, 255)
            val unavailable = ReadOnlyDatabase { error("A lookup must not use the full-text connection") }
            val lookup = SqliteSearchRepository(core = database, coreSearch = unavailable)
            assertEquals(repository.searchableAyahs().single { it.key == key }, lookup.searchableAyah(key))
            assertEquals(null, lookup.searchableAyah(AyahKey(1, 1)))
        }

    @Test
    fun readsEveryAyahInMushafOrderWithItsPageAndBothTexts() =
        runTest {
            val ayahs = repository.searchableAyahs()

            assertEquals(listOf("2:1", "2:2", "2:5", "2:6", "2:255"), ayahs.map { it.key.toString() })
            assertEquals(
                SearchableAyah(
                    AyahKey(2, 255),
                    page = 42,
                    text = "ٱللَّهُ لَآ إِلَٰهَ إِلَّا هُوَ",
                    plainText = "الله لا إله إلا هو",
                ),
                ayahs.last(),
            )
        }
}
