package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.pack.Ornament
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.dataWithContentsOfFile
import platform.posix.getenv
import platform.posix.memcpy
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.DurationUnit
import kotlin.time.TimeSource

/**
 * Measures what the reader pays to decode pages with the production [decodeLineMask], [stackLineMasks] and
 * [decodeOrnament]: the CPU time of one page's 15 line masks stacked into its atlas and the bytes the decoded bitmaps
 * hold. It is the iOS "before/after"
 * number for changes to the decoder (tools/perf/README.md), not a pass/fail check, so it asserts only that it
 * decoded something.
 *
 * The test needs the real data pack. Gradle forwards its `quran-data` folder as
 * `QURAN_PACK_DIR` (shared/ui/build.gradle.kts). Without one (CI, a fresh worktree) the test returns at once; when
 * the pack was named explicitly (`AYWABAYAN_PACK_REQUIRED`) a missing one fails instead, as in shared/data's
 * RealPackTest. The bytes are read before timing starts, so the numbers are decode only, not file I/O.
 *
 * Each result is one line starting with `PERF ` and made of `key=value` pairs, for tools/perf to grep. Pages are
 * decoded one line after another, while the app decodes the 15 lines of a page in parallel: the time is the CPU
 * cost of a page, not the wall time the reader waits for it. Debug test binaries are not optimised; absolute
 * numbers come from the release run (`iosSimulatorArm64ReleaseTest`), and the `build=` field says which one ran.
 */
class LineMaskDecodeTiming {
    @Test
    fun decodeTheLineMasksAndOrnamentsOfSamplePages() {
        val pack = packDirectory() ?: return
        for (page in PAGES) {
            // One slot a line, null for an empty one (page 1 has 8 lines), as the atlas takes them.
            val slots = (1..Mushaf.LINES_PER_PAGE).map { line -> readFile("$pack/lines/$page/$line.png") }
            val count = slots.count { it != null }
            assertTrue(count > 0, "page $page has no line images in $pack")
            // Decoded and stacked into the page's atlas, as PackImageCache does; the lines are freed by the stacking.
            val (median, bitmaps) =
                medianOf {
                    val lines = slots.map { bytes -> bytes?.let(::decodeLineMask) }
                    listOfNotNull(stackLineMasks(page, lines, sample = 1).atlas)
                }
            report("lineMasks", "page=$page lines=$count", median, bitmaps)
        }
        for (night in listOf(false, true)) {
            // The set PackImageCache decodes for a theme: by night without the outline, which it does not draw, and
            // with the day file where there is no night one.
            val names = if (night) Ornament.entries - Ornament.VERSE_MARKER_OUTLINE else Ornament.entries
            val files =
                names.mapNotNull { name ->
                    (if (night) readFile("$pack/ornaments/${name.fileName}_night.png") else null)
                        ?: readFile("$pack/ornaments/${name.fileName}.png")
                }
            val (median, bitmaps) = medianOf { files.map(::decodeOrnament) }
            report("ornaments", "theme=${if (night) "night" else "day"} files=${files.size}", median, bitmaps)
        }
    }

    /** Runs [decode] [WARM_UPS] times untimed, then [RUNS] times timed; returns the median and the last result. */
    private fun medianOf(decode: () -> List<ImageBitmap>): Pair<Duration, List<ImageBitmap>> {
        var last = emptyList<ImageBitmap>()
        repeat(WARM_UPS) { last = decode() }
        val times =
            List(RUNS) {
                val start = TimeSource.Monotonic.markNow()
                last = decode()
                start.elapsedNow()
            }.sorted()
        val median = if (RUNS % 2 == 1) times[RUNS / 2] else (times[RUNS / 2 - 1] + times[RUNS / 2]) / 2
        return median to last
    }

    private fun report(
        what: String,
        fields: String,
        median: Duration,
        bitmaps: List<ImageBitmap>,
    ) {
        val bytes = bitmaps.sumOf { it.width.toLong() * it.height * bytesPerPixel(it.config) }
        val configs = bitmaps.map { it.config }.distinct().joinToString("+")
        println(
            "PERF platform=ios build=$BUILD test=$what $fields runs=$RUNS " +
                "medianMs=${median.toDouble(DurationUnit.MILLISECONDS).format()} " +
                "bytes=$bytes mib=${(bytes / BYTES_PER_MIB).format()} config=$configs",
        )
    }

    private fun bytesPerPixel(config: ImageBitmapConfig): Int =
        when (config) {
            ImageBitmapConfig.Alpha8 -> 1

            ImageBitmapConfig.Rgb565 -> 2

            ImageBitmapConfig.F16 -> 8

            // Argb8888, and Gpu, which Skia-backed bitmaps never report.
            else -> 4
        }

    @OptIn(ExperimentalForeignApi::class)
    private fun packDirectory(): String? {
        val directory = getenv(PACK_DIR_KEY)?.toKString()?.takeIf { it.isNotBlank() }
        val present = directory != null && NSFileManager.defaultManager.fileExistsAtPath("$directory/manifest.json")
        if (!present) {
            check(getenv(PACK_REQUIRED_KEY)?.toKString() != "true") {
                "$PACK_DIR_KEY was set but $directory has no manifest.json"
            }
            // A PERF line too, so a script that expects numbers sees why there are none.
            println("PERF platform=ios build=$BUILD test=skipped reason=noPack dir=${directory ?: "unset"}")
        }
        return directory.takeIf { present }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun readFile(path: String): ByteArray? {
        val data = NSData.dataWithContentsOfFile(path) ?: return null
        val bytes = ByteArray(data.length.toInt())
        if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        return bytes
    }

    private fun Double.format(): String = (kotlin.math.round(this * 100) / 100).toString()

    private companion object {
        /** The first page, a quarter-start page, a middle page and the last page. */
        val PAGES = listOf(1, 50, 300, 604)
        const val WARM_UPS = 3
        const val RUNS = 10
        const val BYTES_PER_MIB = 1024.0 * 1024.0
        const val PACK_DIR_KEY = "QURAN_PACK_DIR"
        const val PACK_REQUIRED_KEY = "AYWABAYAN_PACK_REQUIRED"

        /** Set by Gradle for the release test run; the debug run leaves it unset. */
        @OptIn(ExperimentalForeignApi::class)
        val BUILD: String = getenv("AYWABAYAN_TEST_BUILD")?.toKString() ?: "debug"
    }
}
