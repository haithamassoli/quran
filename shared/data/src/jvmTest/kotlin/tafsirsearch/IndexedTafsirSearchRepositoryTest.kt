package com.haithamassoli.aywabayan.data.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirResults
import com.haithamassoli.aywabayan.data.sqlite.FixtureDatabases
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.coreFixtureRows
import com.haithamassoli.aywabayan.data.sqlite.studyFixtureRows
import com.haithamassoli.aywabayan.data.study.DefaultDownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.DirectoryTafsirSource
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirStorage
import com.haithamassoli.aywabayan.data.study.SqliteStudyRepository
import com.haithamassoli.aywabayan.data.study.TafsirFixtures
import com.haithamassoli.aywabayan.data.study.platformTafsirFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** [IndexedTafsirSearchRepository] on real files and real SQLite, with a few made-up entries. */
class IndexedTafsirSearchRepositoryTest {
    private val studyFile =
        FixtureDatabases.create(
            "study.sql",
            studyFixtureRows +
                "INSERT INTO tafsir VALUES (2275, 1, 'حرم الله الربا وأحل البيع'), (3130, 3, 'نهى عن أكل الربا')",
        )
    private val study = ReadOnlyDatabase { studyFile.path }
    private val core = ReadOnlyDatabase { FixtureDatabases.create("core.sql", coreFixtureRows).path }
    private val sources = TafsirFixtures.directory()
    private val tafsirs = TafsirFixtures.directory()
    private var indexes = TafsirFixtures.directory()
    private val storage = DownloadedTafsirStorage({ tafsirs.path }, platformTafsirFiles())

    private val searchTexts =
        object : TafsirSearchTexts {
            override suspend fun dictionary() = "فوائد البنوك = الربا"

            override suspend fun topics() = listOf("7", "", "أحكام البيع", "2:282,2:255").joinToString("\t")
        }

    @AfterTest
    fun closeDatabases() =
        runBlocking<Unit> {
            study.close()
            core.close()
        }

    private fun CoroutineScope.supervised() = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))

    private fun TestScope.downloads() =
        DefaultDownloadedTafsirRepository(
            storage = storage,
            source = DirectoryTafsirSource(platformTafsirFiles()) { sources.path },
            files = platformTafsirFiles(),
            scope = backgroundScope.supervised(),
            onDeleted = TafsirIndexFiles({ indexes.path })::delete,
        )

    private fun TestScope.repository(downloads: DefaultDownloadedTafsirRepository = downloads()) =
        IndexedTafsirSearchRepository(
            texts = TafsirTexts(study, { studyFile.path }, storage),
            files = TafsirIndexFiles({ indexes.path }),
            searchTexts = searchTexts,
            bundledBooks = SqliteStudyRepository(study, core)::tafsirBooks,
            downloads = downloads,
            scope = backgroundScope.supervised(),
        )

    private suspend fun TafsirSearchRepository.awaitIndexed(count: Int = BUNDLED) =
        books.first { books -> books.size == count && books.none { it.index is IndexState.Preparing } }

    private fun indexOf(slug: String): File? =
        indexes.listFiles().orEmpty().singleOrNull { it.name.startsWith("$slug@") }

    private fun TafsirResults.ayahs() = hits.map { it.ayah }

    @Test
    fun theBooksOfThePackAreSearchedWithTheWordsOfToday() =
        runTest {
            val repository = repository()
            repository.prepare()
            assertTrue(repository.awaitIndexed().all { it.index == IndexState.Ready })

            val results = repository.search("فوائد البنوك")
            assertEquals(setOf(AyahKey(2, 275), AyahKey(3, 130)), results.ayahs().toSet())
            val match = repository.matches(results, 0..19).first { it.ayah == AyahKey(2, 275) }
            assertEquals("mokhtasar", match.book.slug)
            assertEquals(listOf("الربا"), match.snippet.highlights.map { match.snippet.text.substring(it) })
        }

    @Test
    fun aSearchKeepsToTheChosenBooksAndSurah() =
        runTest {
            val repository = repository()
            repository.prepare()
            repository.awaitIndexed()
            assertEquals(listOf(AyahKey(3, 130)), repository.search("الربا", within = setOf("saadi")).ayahs())
            assertEquals(listOf(AyahKey(2, 275)), repository.search("الربا", surah = 2).ayahs())
        }

    @Test
    fun anAyahOnlyATopicLeadsToShowsTheStartOfItsText() =
        runTest {
            val repository = repository()
            repository.prepare()
            repository.awaitIndexed()
            val results = repository.search("آية ٢٥٦")
            assertEquals(
                "آية ٢٥٦",
                repository
                    .matches(results, 0..0)
                    .single()
                    .snippet.text,
            )
            // 2:282 is in no fixture book: a hit without a text to show is left out.
            val topic = repository.search("أحكام البيع")
            assertEquals(listOf(AyahKey(2, 282), AyahKey(2, 255)), topic.topics.single().ayahs)
            assertTrue(AyahKey(2, 255) in topic.ayahs())
            assertTrue(AyahKey(2, 282) !in topic.ayahs())
        }

    @Test
    fun aDownloadedBookIsSearchedAndLeavesNothingWhenItIsDeleted() =
        runTest {
            TafsirFixtures.create(sources, "samani", mapOf(AyahKey(83, 1) to "التطفيف نقص الكيل"))
            val downloads = downloads()
            val repository = repository(downloads)
            repository.prepare()
            repository.awaitIndexed()
            assertEquals(emptyList(), repository.search("التطفيف").ayahs())

            downloads.download("samani")
            repository.awaitIndexed(BUNDLED + 1)
            val results = repository.search("التطفيف")
            assertEquals(listOf(AyahKey(83, 1)), results.ayahs())

            downloads.delete("samani")
            repository.awaitIndexed()
            // Results still on screen when the book goes lose its rows and nothing else.
            assertEquals(emptyList(), repository.matches(results, 0..19))
            assertEquals(emptyList(), repository.search("التطفيف").ayahs())
            assertEquals(null, indexOf("samani"))
        }

    @Test
    fun aDeletedBookTakesItsIndexWithoutASearch() =
        runTest {
            TafsirFixtures.create(sources, "samani", mapOf(AyahKey(83, 1) to "التطفيف نقص الكيل"))
            downloads().download("samani")
            repository().apply { prepare() }.awaitIndexed(BUNDLED + 1)
            assertNotNull(indexOf("samani"))
            // The next start of the app: nothing asked for the search.
            downloads().delete("samani")
            assertEquals(null, indexOf("samani"))
        }

    @Test
    fun anIndexIsKeptUntilItsBookChangesOrItCannotBeRead() =
        runTest {
            repository().apply { prepare() }.awaitIndexed()
            val first = requireNotNull(indexOf("mokhtasar"))
            first.setLastModified(OLD)
            repository().apply { prepare() }.awaitIndexed()
            assertEquals(OLD, indexOf("mokhtasar")?.lastModified())

            // A damaged file is built again.
            first.writeBytes(byteArrayOf(1, 2, 3))
            val repaired = repository().apply { prepare() }
            repaired.awaitIndexed()
            assertTrue(repaired.search("الربا").hits.isNotEmpty())

            // So is one whose damage only a search meets.
            requireNotNull(indexOf("mokhtasar")).run {
                val bytes = readBytes()
                bytes.fill(-1, fromIndex = bytes.size / 2)
                writeBytes(bytes)
            }
            val damaged = repository().apply { prepare() }
            damaged.awaitIndexed()
            assertFails { damaged.search("الربا") }
            damaged.awaitIndexed()
            assertTrue(damaged.search("الربا").hits.isNotEmpty())

            // So is that of another version of the book, and the old one goes.
            studyFile.setLastModified(OLD)
            repository().apply { prepare() }.awaitIndexed()
            assertNotEquals(first.name, indexOf("mokhtasar")?.name)
        }

    @Test
    fun aBookThatCannotBeIndexedDoesNotStopTheOthers() =
        runTest {
            TafsirFixtures.create(sources, "samani", mapOf(AyahKey(83, 1) to "التطفيف نقص الكيل"))
            val downloads = downloads()
            downloads.download("samani")
            File(tafsirs, "samani.db").writeText("not a database")
            val repository = repository(downloads)
            repository.prepare()
            val books = repository.awaitIndexed(BUNDLED + 1)
            assertIs<IndexState.Failed>(books.single { it.book.slug == "samani" }.index)
            assertEquals(BUNDLED, books.count { it.index == IndexState.Ready })
            assertEquals(null, indexOf("samani"))
        }

    @Test
    fun withoutRoomForTheIndexesTheBooksFailAndNothingCrashes() =
        runTest {
            indexes = File(indexes, "a file").apply { writeText("in the way") }
            val repository = repository()
            repository.prepare()
            assertTrue(repository.awaitIndexed().all { it.index is IndexState.Failed })
            assertEquals(listOf("أحكام البيع"), repository.search("أحكام البيع").topics.map { it.name })
        }

    private companion object {
        const val BUNDLED = 6
        const val OLD = 1_000_000_000_000L
    }
}
