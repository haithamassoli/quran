package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.sqlite.queryFirst
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Exercise the production importer with synthetic responses, including a sparse book and shared passages. */
class WahyTafsirSourceTest {
    private val files = platformTafsirFiles()
    private val folder = TafsirFixtures.directory()
    private val bundled = DirectoryTafsirSource(files) { folder.path }
    private val target = File(folder, "download.tmp")

    @Test
    fun directTextWinsOverSharedPassagesAndMissingAyahsStayMissing() {
        val response =
            $$"""
            {
              "1":{"t":"$1$shared$1$ {[2]}","r":"1-3","f":[{"number":2,"footnote":"note"}]},
              "2":{"t":"","r":"1-3"},
              "3":{"t":"own"},
              "4":{"t":"..."},
              "5":{"t":"last","r":"5-99"},
              "8":{"t":"past the end"}
            }
            """.trimIndent()
        BundledSQLiteDriver().open(target.path).use { db ->
            db.createTafsir(DownloadableTafsirs.all.first())
            assertEquals(4, db.importSurah(Surahs.all.first(), response))
            assertEquals(3, db.queryFirst("SELECT count(*) FROM passage") { getInt(0) })
            assertEquals("shared [2]\n\n[2] note", db.loadDownloadedTafsirText(AyahKey(1, 2)))
            assertEquals("own", db.loadDownloadedTafsirText(AyahKey(1, 3)))
            assertNull(db.loadDownloadedTafsirText(AyahKey(1, 4)))
            assertNull(db.loadDownloadedTafsirText(AyahKey(1, 6)))
        }
    }

    @Test
    fun allSurahsAreRequestedOnlyOnDownloadAndTheResultOpensOffline() =
        runTest {
            val requests = mutableListOf<Int>()
            val source =
                WahyTafsirSource(bundled) { id, number ->
                    assertEquals(207, id)
                    requests += number
                    val count = Surahs.all[number - 1].ayahCount
                    """{"1":{"t":"passage $number","r":"1-$count"}}"""
                }
            assertTrue(source.has("samani"))
            assertFalse(source.has("unknown"))
            assertTrue(requests.isEmpty())
            val progress = mutableListOf<Float>()
            source.copyTo("samani", target.path, progress::add)
            assertEquals((1..TOTAL_SURAHS).toList(), requests)
            assertEquals(requests.map { it.toFloat() / TOTAL_SURAHS }, progress)
            BundledSQLiteDriver().open(target.path).use { db ->
                assertNull(db.downloadedTafsirProblem("samani", thorough = true))
                assertEquals("passage 114", db.loadDownloadedTafsirText(AyahKey(114, 6)))
            }
        }

    @Test
    fun bundledCopyDoesNotNeedTheNetwork() =
        runTest {
            val local = TafsirFixtures.create(folder, "samani")
            val source = WahyTafsirSource(bundled) { _, _ -> error("Unexpected network request") }
            source.copyTo("samani", target.path) {}
            assertTrue(local.readBytes().contentEquals(target.readBytes()))
        }

    @Test
    fun incompleteOrMalformedBooksCannotBeInstalled() =
        runTest {
            for (response in listOf("{}", "not json", """{"8":{"t":"outside surah one"}}""")) {
                val source = WahyTafsirSource(bundled) { _, _ -> response }
                val failure = assertFailsWith<TafsirOperationException> { source.copyTo("samani", target.path) {} }
                assertEquals(TafsirOperationException.Reason.InvalidFile, failure.reason)
                target.delete()
            }
        }
}
