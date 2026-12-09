package io.github.haithamassoli44.quran.data.pack

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.LineType
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.data.mushaf.SqliteMushafRepository
import io.github.haithamassoli44.quran.data.study.SqliteStudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTimedValue

/**
 * Checks the repositories against the real data pack built by `tools/quran-data/build_data.py`, wired the way
 * the app wires them. Skipped when no pack has been built: Gradle points `QURAN_PACK_DIR` at
 * `build/quran-pack/quran-data` (or `-Pquran.packDir=…/quran-pack`, or the environment variable).
 */
class RealPackTest {
    private val directory: File? = DirectoryPack.configuredDirectory()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val dataPack by lazy { DirectoryPack(requireNotNull(directory)).let { InstallingDataPack(it, it, scope) } }
    private val databases by lazy { PackDatabases(dataPack) }
    private val mushaf by lazy { SqliteMushafRepository(databases.core) }
    private val study by lazy { SqliteStudyRepository(study = databases.study, core = databases.core) }

    @BeforeTest
    fun requirePack() {
        assumeTrue(
            "No data pack at $directory; build it or set QURAN_PACK_DIR",
            directory != null && File(directory, MANIFEST_FILE_NAME).isFile,
        )
    }

    @AfterTest
    fun close() =
        runBlocking<Unit> {
            if (directory != null && File(directory, MANIFEST_FILE_NAME).isFile) {
                databases.core.close()
                databases.study.close()
            }
            scope.cancel()
        }

    @Test
    fun theBuiltPackMatchesItsManifest() =
        runBlocking<Unit> {
            dataPack.ensureInstalled()
            assertEquals(DataPackState.Ready, dataPack.state.value)
        }

    @Test
    fun everyPageIsConsistent() =
        runBlocking<Unit> {
            val juzs = mushaf.juzs()
            val pages = (1..Mushaf.PAGE_COUNT).map { mushaf.page(it) }

            for ((index, page) in pages.withIndex()) {
                val next = pages.getOrNull(index + 1)
                assertPageIsConsistent(page, next)
                assertEquals(juzs[page.juz - 1].title, page.juzTitle, "page ${page.number}")
            }
            assertEquals(6_236, pages.sumOf { it.markers.size })
            assertEquals(114, pages.sumOf { it.surahHeaders.size })
        }

    /** [next] is the following page, `null` for the last one: an ayah ends on [page] unless it continues there. */
    private fun assertPageIsConsistent(
        page: MushafPage,
        next: MushafPage?,
    ) {
        val where = "page ${page.number}"
        assertEquals((1..Mushaf.LINES_PER_PAGE).toList(), page.lines.map { it.number }, where)
        assertTrue(page.headerSurahs.isNotEmpty(), where)
        assertTrue(page.ayahs.isNotEmpty(), where)

        val continuing =
            next
                ?.ayahs
                ?.map { it.key }
                .orEmpty()
                .toSet()
        val ending = page.ayahs.map { it.key }.filter { it !in continuing }
        assertEquals(ending, page.markers.map { it.ayah }, "$where: markers")

        val headerLines = page.lines.filter { it.type == LineType.SURAH_HEADER }.map { it.number }
        assertEquals(headerLines, page.surahHeaders.map { it.line }, "$where: surah header frames")

        for (line in page.lines) {
            if (line.isEmpty) assertTrue(line.words.isEmpty(), "$where line ${line.number}")
            for (box in line.words) {
                val at = "$where line ${line.number} ${box.word}"
                assertTrue(box.left >= 0f && box.left < box.right && box.right <= 1f, "$at: ${box.left}..${box.right}")
                val segment =
                    page.ayahs
                        .single { it.key == box.word.ayah }
                        .segments
                        .singleOrNull { it.line == line.number }
                // The basmala printed above Al-Baqarah is tappable (words 1..4 of 2:1) but not highlighted with it.
                if (segment == null && line.type == LineType.BASMALA) continue
                assertNotNull(segment, "$at has no ayah segment on its line")
                // The tap boxes come from the Surah app and the rects from the Ayah app. The first word of an
                // ayah may reach up to 1.84 % of the width into the previous ayah's end marker (38 words).
                val tolerance = 0.02f
                assertTrue(
                    box.left >= segment.left - tolerance && box.right <= segment.right + tolerance,
                    "$at: word ${box.left}..${box.right} outside its line rect ${segment.left}..${segment.right}",
                )
            }
        }
    }

    @Test
    fun knownPages() =
        runBlocking<Unit> {
            val first = mushaf.page(1)
            assertEquals("الجزء الأول", first.juzTitle)
            assertEquals(listOf(1), first.headerSurahs)
            assertEquals((1..7).map { AyahKey(1, it) }, first.markers.map { it.ayah })

            val second = mushaf.page(2)
            val basmala = second.lines.single { it.type == LineType.BASMALA }
            assertEquals((1..4).map { WordRef(AyahKey(2, 1), it) }, basmala.words.map { it.word })
            assertEquals(listOf(2), second.surahHeaders.map { it.surah })

            val tenth = mushaf.page(10)
            assertEquals(1, tenth.juz)
            assertEquals(listOf(2), tenth.headerSurahs)
            assertTrue(tenth.lines.all { it.type == LineType.TEXT && !it.isEmpty })

            val last = mushaf.page(604)
            assertEquals(30, last.juz)
            assertEquals("الجزء الثلاثون", last.juzTitle)
            assertEquals(listOf(112, 113, 114), last.surahHeaders.map { it.surah })
            assertEquals(4 + 5 + 6, last.markers.size)
        }

    @Test
    fun aPageLoadsInWellUnderTwentyMilliseconds() =
        runBlocking<Unit> {
            // Warm-up: JIT, SQLite page cache, the cached index lists.
            for (number in 1..Mushaf.PAGE_COUNT) mushaf.page(number)

            // A fresh repository has an empty page cache, so every call below runs the queries.
            val cold = SqliteMushafRepository(databases.core)
            val times = (1..Mushaf.PAGE_COUNT).map { number -> measureTimedValue { cold.page(number) }.duration }
            val slowest = times.max()
            val average = times.fold(Duration.ZERO) { sum, time -> sum + time } / times.size
            println("page(): average $average, slowest $slowest over ${times.size} pages")
            assertTrue(slowest < 20.milliseconds, "slowest page took $slowest")
        }

    @Test
    fun wordStudy() =
        runBlocking<Unit> {
            val bismillah = assertNotNull(study.word(WordRef(AyahKey(1, 1), 1)))
            assertNotNull(bismillah.meaning)
            assertNotNull(bismillah.irab)
            assertEquals("https://resources.surahpedia.com/Word_by-Word/1/001001001.mp3", bismillah.audioUrl)

            val allah = assertNotNull(study.word(WordRef(AyahKey(2, 255), 1)))
            assertFalse(allah.text.isBlank())
            assertNotNull(allah.irab)

            // The basmala printed at the top of Al-Baqarah is studied like the one of Al-Fatihah.
            assertEquals(bismillah.meaning, study.word(WordRef(AyahKey(2, 1), 1))?.meaning)
        }

    @Test
    fun everyTappableWordHasStudyContent() =
        runBlocking<Unit> {
            for (number in 1..Mushaf.PAGE_COUNT) {
                for (box in mushaf.page(number).lines.flatMap { it.words }) {
                    assertNotNull(study.word(box.word), "page $number: no study row for ${box.word}")
                }
            }
        }

    @Test
    fun imagesOrnamentsAndFontsAreReadInPlace() =
        runBlocking<Unit> {
            val files = BundledPackFiles(DirectoryPack(requireNotNull(directory)))
            val pngSignature = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())

            assertTrue(files.lineImage(page = 604, line = 15)!!.copyOf(4).contentEquals(pngSignature))
            // Pages 1 and 2 have empty line slots, which ship no image.
            assertEquals(null, files.lineImage(page = 1, line = 1))
            Ornament.entries.forEach { assertNotNull(files.ornament(it, night = true), "$it") }
            PackFont.entries.forEach { assertNotNull(files.font(it), "$it") }
        }

    @Test
    fun ayatAlKursiHasSixTafsirs() =
        runBlocking<Unit> {
            val tafsirs = study.tafsirs(AyahKey(2, 255))

            assertEquals((1..6).toList(), tafsirs.map { it.book.id })
            assertEquals("mokhtasar", tafsirs.first().book.slug)
            assertTrue(tafsirs.all { it.text.isNotBlank() })
            assertNotNull(study.ayah(AyahKey(2, 255))?.irab)
        }
}
