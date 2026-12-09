package io.github.haithamassoli44.quran.data.mushaf

import androidx.sqlite.SQLiteConnection
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.QuarterEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.data.sqlite.LruCache
import io.github.haithamassoli44.quran.data.sqlite.ReadOnlyDatabase

/**
 * [MushafRepository] over quran-core.db.
 *
 * The database never changes while the app runs, so results are cached: the index lists for good (a few KB),
 * and the most recent pages in an LRU sized for the pager (current page, its neighbours, and a few pages the
 * reader swiped back from). The caches are only touched inside [ReadOnlyDatabase.read], whose lock guards them.
 */
internal class SqliteMushafRepository(
    private val database: ReadOnlyDatabase,
) : MushafRepository {
    private var surahs: List<SurahEntry>? = null
    private var juzs: List<JuzEntry>? = null
    private var quarters: List<QuarterEntry>? = null
    private val pages = LruCache<Int, MushafPage>(capacity = PAGE_CACHE_SIZE)

    override suspend fun page(number: Int): MushafPage {
        require(Mushaf.isValidPage(number)) { "No such page: $number" }
        return database.read { connection ->
            pages.getOrPut(number) {
                connection.loadPage(number, juzs = connection.cachedJuzs(), quarters = connection.cachedQuarters())
            }
        }
    }

    override suspend fun surahs(): List<SurahEntry> =
        database.read { connection -> surahs ?: connection.loadSurahs().also { surahs = it } }

    override suspend fun juzs(): List<JuzEntry> = database.read { it.cachedJuzs() }

    override suspend fun quarters(): List<QuarterEntry> = database.read { it.cachedQuarters() }

    override suspend fun pageOf(ayah: AyahKey): Int =
        database.read { it.loadPageOf(ayah) } ?: error("Ayah $ayah is not in the database")

    private fun SQLiteConnection.cachedJuzs(): List<JuzEntry> = juzs ?: loadJuzs().also { juzs = it }

    private fun SQLiteConnection.cachedQuarters(): List<QuarterEntry> =
        quarters ?: loadQuarters().also { quarters = it }

    private companion object {
        const val PAGE_CACHE_SIZE = 8
    }
}
