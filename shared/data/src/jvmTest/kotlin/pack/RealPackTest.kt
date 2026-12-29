package com.haithamassoli.aywabayan.data.pack

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.links.LinkPlace
import com.haithamassoli.aywabayan.core.mushaf.FrameKind
import com.haithamassoli.aywabayan.core.mushaf.FramePaint
import com.haithamassoli.aywabayan.core.mushaf.LineType
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.mushaf.paintFrame
import com.haithamassoli.aywabayan.core.search.QuranSearch
import com.haithamassoli.aywabayan.core.search.SimilarPassages
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.search.excerpts
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.wird.Quarters
import com.haithamassoli.aywabayan.data.mushaf.SqliteMushafRepository
import com.haithamassoli.aywabayan.data.search.SqliteSearchRepository
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import com.haithamassoli.aywabayan.data.sqlite.query
import com.haithamassoli.aywabayan.data.sqlite.queryFirst
import com.haithamassoli.aywabayan.data.study.SqliteStudyRepository
import com.haithamassoli.aywabayan.data.study.loadAyahTexts
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File
import java.security.MessageDigest
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Checks the repositories against the real data pack ([RealPack] says where it comes from), wired the way the app
 * wires them. These are correctness checks only, safe on a shared CI runner: how fast a page loads is
 * [PageLoadTiming], which `jvmTest` leaves out.
 */
class RealPackTest {
    private val pack = RealPack()
    private val directory get() = pack.directory
    private val dataPack get() = pack.dataPack
    private val databases get() = pack.databases
    private val mushaf by lazy { SqliteMushafRepository(databases.core) }
    private val study by lazy { SqliteStudyRepository(study = databases.study, core = databases.core) }

    @BeforeTest
    fun requirePack() = pack.requirePresent()

    @AfterTest
    fun close() = pack.close()

    @Test
    fun theInstallerAcceptsTheBuiltPack() =
        runBlocking<Unit> {
            // What the app checks at runtime: the schema version and the database sizes.
            dataPack.ensureInstalled()
            assertEquals(DataPackState.Ready, dataPack.state.value)
        }

    @Test
    fun theQuartersBeginOnThePagesThatTheCoreHasThemOn() {
        val pages =
            runBlocking {
                databases.core.read { it.query("SELECT page FROM quarter ORDER BY quarter") { getLong(0).toInt() } }
            }
        assertEquals(pages, Quarters.starts)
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

    /** A link to a hizb opens its page before the pack is there, from a list in the code. */
    @Test
    fun aLinkToAHizbOpensThePageItStartsOn() =
        runBlocking<Unit> {
            val starts = mushaf.quarters().chunked(4).map { it.first().start }
            assertEquals(starts.map { mushaf.pageOf(it) }, (1..60).map { LinkPlace.Hizb(it).page })
        }

    @Test
    fun theAyahTextsOfEverySurahOnEveryPageMatchTheColumnQuery() =
        runBlocking<Unit> {
            databases.core.read { connection ->
                val spans =
                    connection.query("SELECT surah, MIN(ayah), MAX(ayah) FROM ayah GROUP BY page, surah") {
                        getInt(0) to getInt(1)..getInt(2)
                    }
                assertEquals(668, spans.size)
                for ((surah, ayahs) in spans) {
                    // The query loadAyahTexts used before it read a range of the primary key.
                    val expected =
                        connection.query(
                            "SELECT ayah, text_uthmani, text_imlaei FROM ayah " +
                                "WHERE surah = ? AND ayah BETWEEN ? AND ? ORDER BY ayah",
                            {
                                bindInt(1, surah)
                                bindInt(2, ayahs.first)
                                bindInt(3, ayahs.last)
                            },
                        ) { AyahTexts(AyahKey(surah, getInt(0)), uthmani = getText(1), imlaei = getText(2)) }
                    assertEquals(expected, connection.loadAyahTexts(surah, ayahs), "surah $surah, ayahs $ayahs")
                }
            }
        }

    /** The vertical text mushaf puts each ayah under one page, and its reading position names that page. */
    @Test
    fun theWholeTextHasEveryAyahOnThePageOfItsNumber() =
        runBlocking<Unit> {
            val text = study.quranText()
            assertEquals(6_236, text.size)
            assertEquals(text.map { it.key }.sorted(), text.map { it.key })
            assertTrue(text.all { it.text.isNotBlank() })
            val numbers = (1..Mushaf.PAGE_COUNT).flatMap { page -> mushaf.page(page).markers.map { it.ayah to page } }
            assertEquals(numbers.toMap(), text.associate { it.key to it.page })
        }

    private suspend fun quarterOf(ayah: AyahKey): Int? =
        databases.core.read { connection ->
            connection.queryFirst("SELECT quarter FROM ayah WHERE ayah_key = ?", { bindInt(1, ayah.dbKey) }) {
                getInt(0)
            }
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
    fun theWordsOfEveryAyahAreAllTheWords() =
        runBlocking<Unit> {
            var count = 0
            for (surah in Surahs.all) {
                for (ayah in 1..surah.ayahCount) {
                    val key = AyahKey(surah.number, ayah)
                    val words = study.wordsOf(key)
                    assertEquals((1..words.size).toList(), words.map { it.ref.word }, "$key")
                    assertTrue(words.all { it.ref.ayah == key && it.wordFrequency != null }, "$key")
                    count += words.size
                }
            }
            assertEquals(77_436, count)
            assertEquals(study.word(WordRef(AyahKey(2, 255), 1)), study.wordsOf(AyahKey(2, 255)).first())
        }

    @Test
    fun theBasmalaWordsOfAlBaqarahHaveTheStatisticsOfAlFatihahButNoRanks() =
        runBlocking<Unit> {
            val fatiha = study.wordsOf(AyahKey(1, 1))
            val baqarah = study.wordsOf(AyahKey(2, 1))

            assertEquals(5, baqarah.size)
            for ((basmala, original) in baqarah.take(4).zip(fatiha)) {
                // The ranks place 1:1's occurrence in mushaf order, so the copy has none.
                val expected =
                    original.copy(ref = basmala.ref, audioUrl = basmala.audioUrl, wordRank = null, rootRank = null)
                assertEquals(expected, basmala)
            }
            // ٱلرَّحِيمِ: 6 times in 5 surahs and 6 ayahs, the 2nd word of root رحم (at 1:1).
            val rahim = fatiha[3]
            assertEquals(
                listOf(6, 5, 6, 1),
                rahim.run { listOf(wordFrequency, wordSurahCount, wordAyahCount, wordRank) },
            )
            assertEquals(
                listOf(339, 62, 313, 2),
                rahim.run { listOf(rootFrequency, rootSurahCount, rootAyahCount, rootRank) },
            )
            assertEquals("الم", baqarah[4].text)
        }

    @Test
    fun wordsWithTwoRootsHaveNoRootCounts() =
        runBlocking<Unit> {
            // «وَمِمَّا»: the source counts مِن and ما separately («مِن: 3226، ما: 2591»).
            val wamimma = assertNotNull(study.word(WordRef(AyahKey(2, 3), 6)))
            assertEquals(11, wamimma.wordFrequency)
            assertEquals(null, wamimma.rootFrequency)
            assertEquals(null, wamimma.rootRank)
        }

    @Test
    fun everySurahHasItsStudy() =
        runBlocking<Unit> {
            val orders = mutableSetOf<Int>()
            for (surah in mushaf.surahs()) {
                val sciences = assertNotNull(study.surah(surah.number), "surah ${surah.number}")
                val texts =
                    sciences.run { listOf(names, revelation, virtues, goals, ayahCountDani, ayahCountJabari) }
                assertTrue(texts.all { !it.isNullOrBlank() && '\r' !in it }, "surah ${surah.number}")
                assertEquals(surah.ayahCount, sciences.statistics.ayahCount, "surah ${surah.number}")
                assertTrue(sciences.statistics.period in setOf("مكية", "مدنية"))
                orders += sciences.statistics.revelationOrder
            }
            assertEquals((1..114).toSet(), orders)
            assertEquals(null, study.surah(115))
        }

    @Test
    fun surahStatisticsTheSourceHasNoneOfAreNull() =
        runBlocking<Unit> {
            val baqarah = assertNotNull(study.surah(2)).statistics
            assertEquals(284, baqarah.uniqueAyahCount)
            assertEquals("47/122/134/141", baqarah.repeatedAyahs)
            assertEquals(null, baqarah.lettersMissing) // «لا يوجد»
            assertEquals(null, baqarah.harakatInEveryAyah) // "0"

            // Every word of Al-Kawthar occurs once: the source shows a bar of tatweels as its most frequent word.
            val kawthar = assertNotNull(study.surah(108)).statistics
            assertEquals(null, kawthar.mostFrequentWords)
            assertEquals(null, kawthar.repeatedAyahs)
            assertEquals(10, kawthar.wordCount)
        }

    @Test
    fun everyPageHasBenefits() =
        runBlocking<Unit> {
            val benefits = (1..Mushaf.PAGE_COUNT).map { study.pageBenefits(it) }

            assertTrue(benefits.all { it.isNotEmpty() }, "a page without benefits")
            assertEquals(2_212, benefits.sumOf { it.size })
            assertTrue(benefits.flatten().all { it.isNotBlank() && it == it.trim() && !it.startsWith("•") })
            assertTrue(benefits.first().first().startsWith("افتتح الله تعالى كتابه بالبسملة"))
            assertEquals(emptyList(), study.pageBenefits(605))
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
    fun thePaintedThemesKnowThePartsOfEveryFrame() {
        val kinds =
            mapOf(
                Ornament.CHAPTER_HEADER to FrameKind.SURAH,
                Ornament.VERSE_MARKER to FrameKind.AYAH,
                Ornament.VERSE_MARKER_OUTLINE to FrameKind.AYAH,
                Ornament.PAGE_MARKER to FrameKind.PAGE,
                Ornament.QUARTER_MARKER_LEFT to FrameKind.PAGE,
                Ornament.QUARTER_MARKER_RIGHT to FrameKind.PAGE,
            )
        for ((name, kind) in kinds) {
            val image = ImageIO.read(File(requireNotNull(directory), "ornaments/${name.fileName}.png"))
            val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
            paintFrame(pixels, image.width, kind, FramePaint.GREEN, night = false)
            // A part whose colour is not known, in a pack with other drawings, would be painted as an outline.
            val outline = pixels.count { it == 0xFF24312A.toInt() }.toDouble() / pixels.size
            assertTrue(outline in 0.05..0.2, "$name: $outline")
        }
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

    @Test
    fun juzPreviewsMatchTheFullSearchIndex() =
        runBlocking<Unit> {
            val repository = SqliteSearchRepository(databases.core, databases.coreSearch)
            val index = QuranSearch(repository.searchableAyahs())
            for (juz in mushaf.juzs()) {
                val preview = assertNotNull(repository.searchableAyah(juz.start))
                // A mismatch should name the juz without printing either text in the test log.
                assertTrue(preview == index.ayah(juz.start), "Wrong opening ayah for juz ${juz.number}")
            }
        }

    @Test
    fun reorderedPhrasesAreEachOthersClosestMatch() =
        runBlocking {
            val rows = SqliteSearchRepository(databases.core, databases.coreSearch).searchableAyahs()
            val index = SimilarPassages(rows.map { it.text })

            fun closest(key: AyahKey) = rows[index.matches(rows.indexOfFirst { it.key == key }).first()].key
            assertEquals(AyahKey(7, 161), closest(AyahKey(2, 58)))
            assertEquals(AyahKey(2, 58), closest(AyahKey(7, 161)))
        }

    /** The importer (tools/quran-data/similar.py) says which words differ by the same rule as the comparison does. */
    @Test
    fun theTableOfSimilarPassagesFitsTheMushaf() =
        runBlocking {
            val rows = SqliteSearchRepository(databases.core, databases.coreSearch).searchableAyahs()
            val texts = rows.associate { it.key to it.text }
            val lines =
                File(
                    System.getProperty("aywabayan.tafsirSearchDir"),
                    "similar.tsv",
                ).readLines().filterNot { it.startsWith("#") }
            assertTrue(lines.size > 1900)
            // An entry of its own: a card can join several.
            val cards =
                lines.map { line ->
                    SimilarTable(line).let { table -> rows.firstNotNullOf { table.of(it.key).firstOrNull() } }
                }
            val pairs = cards.filter { it.places.size == 2 }
            for (card in pairs) {
                for (excerpt in card.excerpts(null, texts::get)) {
                    val shown = excerpt.words.filter { it.inside }
                    assertEquals(excerpt.place.different.size, shown.count { it.different }, "${excerpt.place}")
                }
            }
        }

    @Test
    fun theUnitsOfMemorizationAreThoseOfTheMushaf() =
        runBlocking<Unit> {
            val rows =
                databases.core.read { connection ->
                    connection.query(
                        "SELECT page, surah, MIN(ayah), MAX(ayah), MAX(line) - MIN(line) + 1 FROM word_box " +
                            "GROUP BY page, surah ORDER BY page, surah",
                    ) { List(5, ::getInt) }
                }
            assertEquals(rows, MushafUnits.all.map { listOf(it.page, it.surah, it.firstAyah, it.lastAyah, it.lines()) })
        }

    @Test
    fun everyAyahIsFoundByItsOwnText() =
        runBlocking<Unit> {
            val ayahs = SqliteSearchRepository(databases.core, databases.coreSearch).searchableAyahs()
            val search = QuranSearch(ayahs)

            assertEquals(Surahs.all.sumOf { it.ayahCount }, ayahs.size)
            assertEquals(ayahs.sortedBy { it.key }, ayahs)
            assertTrue(ayahs.all { Mushaf.isValidPage(it.page) && it.text.isNotBlank() })
            // Checks the plain text against the normaliser the queries go through, without quoting the pack here.
            for (ayah in ayahs) {
                assertTrue(ayah in search.search(ayah.plainText).ayahs, "${ayah.key} is not found by its text")
            }
        }
}
