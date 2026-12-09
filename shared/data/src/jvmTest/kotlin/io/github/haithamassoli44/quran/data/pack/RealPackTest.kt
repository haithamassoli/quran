package io.github.haithamassoli44.quran.data.pack

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.LineType
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.data.mushaf.SqliteMushafRepository
import io.github.haithamassoli44.quran.data.sqlite.dbKey
import io.github.haithamassoli44.quran.data.sqlite.queryFirst
import io.github.haithamassoli44.quran.data.study.SqliteStudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assume.assumeTrue
import java.io.File
import java.security.MessageDigest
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
 * the app wires them.
 *
 * Gradle passes the pack folder as the `QURAN_PACK_DIR` system property: the `QURAN_PACK_DIR` environment
 * variable, which names the `quran-data` folder itself, else `<quran.packDir>/quran-data` for the Gradle property
 * `-Pquran.packDir`, which names its parent, else `build/quran-pack/quran-data`. The tests are skipped when the
 * default folder holds no pack (CI), and fail when a pack was named explicitly but is not there.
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
        val present = directory != null && File(directory, MANIFEST_FILE_NAME).isFile
        // An IDE run gets no system property from Gradle, but may set the environment variable.
        val explicit =
            System.getProperty(PACK_REQUIRED_KEY) == "true" ||
                !System.getenv(DirectoryPack.PACK_DIR_KEY).isNullOrBlank()
        if (explicit) {
            require(present) {
                "QURAN_PACK_DIR/quran.packDir was set but $directory has no $MANIFEST_FILE_NAME " +
                    "(QURAN_PACK_DIR names the quran-data folder; quran.packDir names its parent)"
            }
        } else {
            assumeTrue("No data pack at $directory; build it or set QURAN_PACK_DIR", present)
        }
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
    fun theInstallerAcceptsTheBuiltPack() =
        runBlocking<Unit> {
            // What the app checks at runtime: the schema version and the database sizes.
            dataPack.ensureInstalled()
            assertEquals(DataPackState.Ready, dataPack.state.value)
        }

    @Test
    fun theBuiltPackMatchesItsManifest() {
        val root = requireNotNull(directory)
        // Parsed as plain JSON: PackManifest keeps only what the app reads and drops `directories`.
        val manifest = Json.parseToJsonElement(File(root, MANIFEST_FILE_NAME).readText()).jsonObject
        val files = manifest.getValue("files").jsonObject
        assertTrue(Ornament.entries.all { "ornaments/${it.fileName}.png" in files }, "ornaments in ${files.keys}")
        assertTrue(PackFont.entries.all { "fonts/${it.fileName}" in files }, "fonts in ${files.keys}")
        for ((name, entry) in files) {
            val file = File(root, name)
            assertTrue(file.isFile, "$name is missing")
            assertEquals(
                entry.jsonObject
                    .getValue("bytes")
                    .jsonPrimitive.long,
                file.length(),
                "$name: bytes",
            )
            assertEquals(
                entry.jsonObject
                    .getValue("sha256")
                    .jsonPrimitive.content,
                file.sha256(),
                "$name: sha256",
            )
        }

        val lines =
            manifest
                .getValue("directories")
                .jsonObject
                .getValue("lines")
                .jsonObject
        val images = File(root, "lines").walkTopDown().filter { it.isFile && it.extension == "png" }.toList()
        assertEquals(lines.getValue("files").jsonPrimitive.int, images.size, "line images")
        assertEquals(lines.getValue("bytes").jsonPrimitive.long, images.sumOf { it.length() }, "line image bytes")
    }

    private fun File.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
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
    fun quartersStartAtTheAyahWithTheHizbSign() =
        runBlocking<Unit> {
            val quarters = mushaf.quarters()
            // QuranNajm's own columns disagree for these two; the builder corrects them (QUARTER_START_OVERRIDES).
            assertEquals(AyahKey(9, 111), quarters[82 - 1].start)
            assertEquals(AyahKey(26, 111), quarters[149 - 1].start)
            // 26:111 opens with the hizb sign and is listed whole.
            val text = assertNotNull(study.ayah(AyahKey(26, 111))).textUthmani
            assertEquals(text.removePrefix("۞").trim(), quarters[149 - 1].startText)
            assertEquals(5, quarters[149 - 1].startText.split(' ').size)
            assertEquals(81, quarterOf(AyahKey(9, 110)))
            assertEquals(82, quarterOf(AyahKey(9, 111)))
            assertEquals(148, quarterOf(AyahKey(26, 102)))
            assertEquals(148, quarterOf(AyahKey(26, 110)))
            assertEquals(149, quarterOf(AyahKey(26, 111)))
        }

    private suspend fun quarterOf(ayah: AyahKey): Int? =
        databases.core.read { connection ->
            connection.queryFirst("SELECT quarter FROM ayah WHERE ayah_key = ?", { bindInt(1, ayah.dbKey) }) {
                getInt(0)
            }
        }

    @Test
    fun aPageLoadsInWellUnderTwentyMilliseconds() =
        runBlocking<Unit> {
            // Warm-up: JIT, SQLite page cache, the cached index lists.
            for (number in 1..Mushaf.PAGE_COUNT) mushaf.page(number)

            // A fresh repository has an empty page cache, so every call below runs the queries.
            val cold = SqliteMushafRepository(databases.core)
            val times =
                (1..Mushaf.PAGE_COUNT).map { number -> measureTimedValue { cold.page(number) }.duration }.sorted()
            val p95 = times[times.size * 95 / 100]
            val slowest = times.last()
            val average = times.fold(Duration.ZERO) { sum, time -> sum + time } / times.size
            println("page(): average $average, p95 $p95, slowest $slowest over ${times.size} pages")
            // The 95th percentile, not the maximum: one GC pause or a busy machine must not fail the build.
            assertTrue(p95 < 20.milliseconds, "95 % of the pages took up to $p95")
            assertTrue(slowest < 250.milliseconds, "slowest page took $slowest")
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

    private companion object {
        const val PACK_REQUIRED_KEY = "quran.packRequired"
    }
}
