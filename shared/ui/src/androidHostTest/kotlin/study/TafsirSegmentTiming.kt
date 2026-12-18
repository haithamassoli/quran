package com.haithamassoli.aywabayan.ui.study

import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

/**
 * How long finding the segments a reader can highlight takes on the longest tafsirs of the real pack: الطبري on
 * 2:196 (about 170k characters), and the الطبري entries of page 36 (about 235k in all), which the tafsir mode parses
 * when that page opens. It times [studyDocument] with and without its segments, on the host JVM: the difference is
 * what highlighting adds to a page load, off the main thread.
 *
 * A wall-clock budget fails on a busy machine as easily as on slow code, so `testAndroidHostTest` leaves every
 * `*Timing` class out, and only `-Paywabayan.timing` runs them, by hand (tools/perf/README.md, "Tafsir segments on
 * the host"). The texts are read with the `sqlite3` command line tool: the host tests have no SQLite driver. Without
 * a pack the test skips itself, unless one was named.
 */
class TafsirSegmentTiming {
    private val pack = File(System.getProperty("QURAN_PACK_DIR").orEmpty())
    private val required = System.getProperty("aywabayan.packRequired") == "true"

    @Test
    fun segmentingTheLongestTafsirsCostsLittleNextToParsingThem() {
        val study = File(pack, "quran-study.db")
        if (!study.isFile) {
            check(!required) { "No data pack at $pack" }
            println("Skipped: no data pack at $pack")
            return
        }
        val longest = texts("SELECT hex(text) FROM tafsir WHERE ayah_key = 2196 AND book = $TABARI")
        val page =
            texts(
                "ATTACH '${File(pack, "quran-core.db")}' AS core; SELECT hex(text) FROM tafsir " +
                    "WHERE book = $TABARI AND ayah_key IN (SELECT ayah_key FROM core.ayah WHERE page = 36) " +
                    "ORDER BY ayah_key",
            )
        val entry = measure("tabari2196", longest)
        val wholePage = measure("tabariPage36", page)
        // Generous: on an M-series Mac the segments of the whole page take about 5 ms.
        assertTrue(entry < 100.milliseconds, "the segments of 2:196 took $entry")
        assertTrue(wholePage < 150.milliseconds, "the segments of page 36 took $wholePage")
    }

    /** Prints a `PERF` line for [raws] and returns the median time their segments add to parsing them. */
    private fun measure(
        name: String,
        raws: List<String>,
    ): Duration {
        repeat(WARM_UP) { raws.forEach { raw -> studyDocument(raw, segmented = true) } }
        val plain = median { raws.forEach { raw -> studyDocument(raw) } }
        val segmented = median { raws.forEach { raw -> studyDocument(raw, segmented = true) } }
        val keys = median { raws.forEach { raw -> studySegmentKeys(raw) } }
        val segments = raws.sumOf { raw -> studyDocument(raw, segmented = true).segments?.count ?: 0 }
        println(
            "PERF platform=androidHost test=tafsirSegments text=$name entries=${raws.size} " +
                "chars=${raws.sumOf { it.length }} segments=$segments runs=$RUNS parseMs=${plain.ms()} " +
                "parseAndSegmentMs=${segmented.ms()} segmentMs=${(segmented - plain).ms()} keysMs=${keys.ms()}",
        )
        return segmented - plain
    }

    private fun median(block: () -> Unit): Duration = List(RUNS) { measureTime(block) }.sorted()[RUNS / 2]

    /** The texts [sql] selects, as hex so that line breaks in them survive the command line output. */
    private fun texts(sql: String): List<String> {
        val process =
            ProcessBuilder(
                "sqlite3",
                File(pack, "quran-study.db").path,
                sql,
            ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0) { output }
        return output.lines().filter { it.isNotBlank() }.map { hex -> hex.hexToByteArray().decodeToString() }
    }

    private fun Duration.ms() = "%.2f".format(Locale.ROOT, inWholeNanoseconds / NANOS_PER_MILLI)

    private companion object {
        const val TABARI = 6
        const val WARM_UP = 5
        const val RUNS = 11
        const val PROCESS_TIMEOUT_SECONDS = 30L
        const val NANOS_PER_MILLI = 1e6
    }
}
