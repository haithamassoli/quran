package com.haithamassoli.aywabayan.data.pack

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.mushaf.SqliteMushafRepository
import kotlinx.coroutines.runBlocking
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTimedValue

/**
 * How long [SqliteMushafRepository.page] takes on the real pack ([RealPack]), with a budget it must stay under.
 *
 * A wall-clock budget fails on a busy machine as easily as on slow code, so this is not part of the correctness
 * gate: `jvmTest` leaves every `*Timing` class out, and only the `jvmPackTiming` task runs it, by hand
 * (tools/perf/README.md, "Page loads on the JVM"). It prints one `PERF` line for before/after comparisons.
 */
class PageLoadTiming {
    private val pack = RealPack()

    @BeforeTest
    fun requirePack() = pack.requirePresent()

    @AfterTest
    fun close() = pack.close()

    @Test
    fun aPageLoadsInWellUnderTwentyMilliseconds() =
        runBlocking<Unit> {
            // Warm-up: JIT, SQLite page cache, the cached index lists.
            val warm = SqliteMushafRepository(pack.databases.core)
            for (number in 1..Mushaf.PAGE_COUNT) warm.page(number)

            // A fresh repository has an empty page cache, so every call below runs the queries.
            val cold = SqliteMushafRepository(pack.databases.core)
            val times =
                (1..Mushaf.PAGE_COUNT).map { number -> measureTimedValue { cold.page(number) }.duration }.sorted()
            val p95 = times[times.size * 95 / 100]
            val slowest = times.last()
            val average = times.fold(Duration.ZERO) { sum, time -> sum + time } / times.size
            println(
                "PERF platform=jvm test=pageLoad pages=${times.size} " +
                    "averageMs=${average.ms()} p95Ms=${p95.ms()} maxMs=${slowest.ms()}",
            )
            // The 95th percentile, not the maximum: one GC pause must not fail the run.
            assertTrue(p95 < 20.milliseconds, "95 % of the pages took up to $p95")
            assertTrue(slowest < 250.milliseconds, "slowest page took $slowest")
        }

    private fun Duration.ms() = "%.3f".format(Locale.ROOT, inWholeNanoseconds / 1e6)
}
