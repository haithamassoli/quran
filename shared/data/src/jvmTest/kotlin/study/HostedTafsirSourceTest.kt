package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.GzipSink
import okio.buffer
import okio.use
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The path from our own copy of a book to an installable database. */
class HostedTafsirSourceTest {
    private val folder = TafsirFixtures.directory()
    private val bundled = DirectoryTafsirSource(platformTafsirFiles()) { folder.path }
    private val others = WahyTafsirSource(bundled) { _, _ -> error("Unexpected request to Wahy") }
    private val target = File(folder, "download.tmp")
    private val packed = File("${target.path}$DUMP_SUFFIX")

    /** A source whose download is [lines], cut after [keep] of its compressed bytes. */
    private fun source(
        lines: String,
        keep: Double = 1.0,
    ) = HostedTafsirSource(bundled, others) { book, path, onProgress ->
        assertTrue(book.url.startsWith("https://models.assoli.site/tafsirs/muharrar-"), book.url)
        GzipSink(FileSystem.SYSTEM.sink(path)).buffer().use { it.writeUtf8(lines) }
        val whole = packed.readBytes()
        packed.writeBytes(whole.copyOf((whole.size * keep).toInt()))
        onProgress(1f)
    }

    /** Every surah up to [last] with one passage, which all its ayahs share. */
    private fun book(last: Int = Surahs.all.size): String =
        Surahs.all.take(last).joinToString("") { surah ->
            val verses = (1..surah.ayahCount).joinToString(",") { "\"$it\":1" }
            """{"surah":${surah.number},"passages":{"1":"شرح ${surah.number}"},"verses":{$verses}}""" + "\n"
        }

    @Test
    fun aFileBecomesADatabaseThatOpensOffline() =
        runTest {
            val progress = mutableListOf<Float>()
            // The first line may name the source of the book, which is not part of the surah.
            val credited = book().replaceFirst("{", """{"source":{"version":"2026-12-25"},""")
            source(credited).copyTo("muharrar", target.path, progress::add)
            BundledSQLiteDriver().open(target.path).use { db ->
                assertNull(db.downloadedTafsirProblem("muharrar", thorough = true))
                assertEquals("شرح 2", db.loadDownloadedTafsirText(AyahKey(2, 286)))
                assertEquals("شرح 114", db.loadDownloadedTafsirText(AyahKey(114, 6)))
            }
            assertEquals(progress.sorted(), progress)
            assertEquals(1f, progress.last())
            assertFalse(packed.exists())
        }

    @Test
    fun cutShortForeignOrIncompleteFilesCannotBeInstalled() =
        runTest {
            val sources =
                listOf(
                    source(book(), keep = 0.5),
                    source("<html>"),
                    source(book().dropLast(9)),
                    source(book(last = 113)),
                    source(book().replace(""""شرح 2"""", """" """")),
                    source(book().replace("""{"1":"شرح 2"}""", "{}")),
                    source(book().replace(""""6":1}}""" + "\n", """"7":1}}""" + "\n")),
                )
            for (source in sources) {
                val failure = assertFailsWith<TafsirOperationException> { source.copyTo("muharrar", target.path) {} }
                assertEquals(TafsirOperationException.Reason.InvalidFile, failure.reason)
                assertFalse(packed.exists())
                target.delete()
            }
        }

    @Test
    fun aBundledCopyDoesNotNeedTheNetwork() =
        runTest {
            val local = TafsirFixtures.create(folder, "muharrar")
            HostedTafsirSource(bundled, others) { _, _, _ -> error("Unexpected request") }
                .copyTo("muharrar", target.path) {}
            assertTrue(local.readBytes().contentEquals(target.readBytes()))
        }
}
