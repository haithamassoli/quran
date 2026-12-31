package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.data.sqlite.FixtureDatabases
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.coreFixtureRows
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.GzipSink
import okio.Path.Companion.toOkioPath
import okio.buffer
import okio.use
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The path from a downloaded dump to an installable database. The text rules are tested in shared/core. */
class QuranpediaTafsirSourceTest {
    private val folder = TafsirFixtures.directory()
    private val bundled = DirectoryTafsirSource(platformTafsirFiles()) { folder.path }
    private val others = WahyTafsirSource(bundled) { _, _ -> error("Unexpected request to Wahy") }
    private val core = ReadOnlyDatabase { FixtureDatabases.create("core.sql", coreFixtureRows).path }
    private val target = File(folder, "download.tmp")
    private val dump = File("${target.path}$DUMP_SUFFIX")

    @AfterTest
    fun closeDatabase() = runBlocking<Unit> { core.close() }

    /** A source whose download is [json], cut after [keep] of its compressed bytes. */
    private fun source(
        json: String,
        keep: Double = 1.0,
    ) = QuranpediaTafsirSource(bundled, others, core) { book, path, onProgress ->
        assertEquals("https://quranpedia.net/dumps/tafsir-book-319.json.gz", book.url)
        GzipSink(FileSystem.SYSTEM.sink(path)).buffer().use { it.writeUtf8(json) }
        val whole = dump.readBytes()
        dump.writeBytes(whole.copyOf((whole.size * keep).toInt()))
        onProgress(1f)
    }

    /** Every surah up to [last] with one page of its own, which all its ayahs share. */
    private fun book(last: Int = Surahs.all.size): String {
        val ayahs =
            Surahs.all.take(last).flatMap { surah ->
                (1..surah.ayahCount).map {
                    val text = "شرح ${surah.number}"
                    """{"surah":${surah.number},"ayah":$it,"content":[{"text":"$text","part":"1","page":99,"ayahs":""}]}"""
                }
            }
        return """{"license":{},"ayahs":[${ayahs.joinToString(",")}]}"""
    }

    @Test
    fun aDumpBecomesADatabaseThatOpensOffline() =
        runTest {
            val progress = mutableListOf<Float>()
            source(book()).copyTo("baydawi", target.path, progress::add)
            BundledSQLiteDriver().open(target.path).use { db ->
                assertNull(db.downloadedTafsirProblem("baydawi", thorough = true))
                assertEquals("شرح 114", db.loadDownloadedTafsirText(AyahKey(114, 6)))
            }
            assertEquals(progress.sorted(), progress)
            assertEquals(1f, progress.last())
            assertFalse(dump.exists())
        }

    @Test
    fun cutShortForeignOrIncompleteFilesCannotBeInstalled() =
        runTest {
            val sources =
                listOf(
                    source(book(), keep = 0.5),
                    source("<html>"),
                    source(book().dropLast(9)),
                    source(book(last = 60)),
                )
            for (source in sources) {
                val failure = assertFailsWith<TafsirOperationException> { source.copyTo("baydawi", target.path) {} }
                assertEquals(TafsirOperationException.Reason.InvalidFile, failure.reason)
                assertFalse(dump.exists())
                target.delete()
            }
        }

    @Test
    fun aBundledCopyDoesNotNeedTheNetwork() =
        runTest {
            val local = TafsirFixtures.create(folder, "baydawi")
            QuranpediaTafsirSource(bundled, others, core) { _, _, _ -> error("Unexpected request") }
                .copyTo("baydawi", target.path) {}
            assertTrue(local.readBytes().contentEquals(target.readBytes()))
        }

    @Test
    fun aBookWeKeepACopyOfIsNeverTakenAsADump() =
        runTest {
            val hosted =
                HostedTafsirSource(bundled, others) { book, _, _ ->
                    throw TafsirOperationException(TafsirOperationException.Reason.Network, book.file)
                }
            val source =
                QuranpediaTafsirSource(bundled, hosted, core) { _, _, _ -> error("189 MB of the reader's data") }
            // Not even when the copy cannot be had: the list promised a small download.
            val failure = assertFailsWith<TafsirOperationException> { source.copyTo("bahr-muhit", target.path) {} }
            assertEquals("bahr-muhit-1.jsonl.gz", failure.message)
        }

    @Test
    fun aDumpLeftByAKilledAppIsRemovedAtTheNextStart() =
        runTest {
            val left = File(folder, "baydawi.db.tmp$DUMP_SUFFIX").apply { writeText("part") }
            val storage = DownloadedTafsirStorage({ folder.path }, platformTafsirFiles())
            DownloadedTafsirDisk(storage, bundled, platformTafsirFiles()).stateOf("baydawi")
            assertFalse(left.toOkioPath().let(FileSystem.SYSTEM::exists))
        }
}
