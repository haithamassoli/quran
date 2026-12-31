package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.network.UnansweredException
import com.haithamassoli.aywabayan.data.sqlite.queryFirst
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** Exercise the production importer with synthetic responses, including a sparse book and shared passages. */
@OptIn(ExperimentalCoroutinesApi::class)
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

    /** The answer for the surah [number]: one passage for all of it. */
    private fun whole(number: Int) = """{"1":{"t":"passage $number","r":"1-${Surahs.all[number - 1].ayahCount}"}}"""

    @Test
    fun surahsThatArriveInAnyOrderMakeTheSameBookAndFewAreHeldAtOnce() =
        runTest {
            var asked = 0
            val progress = mutableListOf<Float>()
            val source =
                WahyTafsirSource(bundled) { _, number ->
                    asked++
                    // Asked for and not written yet: on the way or in memory.
                    assertTrue(asked - progress.size <= 3)
                    // The later of a few arrives first.
                    delay(100L - number % 4 * 30)
                    whole(number)
                }
            source.copyTo("samani", target.path, progress::add)
            assertEquals((1..TOTAL_SURAHS).map { it.toFloat() / TOTAL_SURAHS }, progress)
            // Side by side, or it would have taken as long as all of the answers together.
            assertTrue(testScheduler.currentTime < 114 * 55 / 2)
            BundledSQLiteDriver().open(target.path).use { db ->
                assertNull(db.downloadedTafsirProblem("samani", thorough = true))
                for (surah in Surahs.all) {
                    val last = AyahKey(surah.number, surah.ayahCount)
                    assertEquals("passage ${surah.number}", db.loadDownloadedTafsirText(last))
                }
            }
        }

    @Test
    fun aSurahKeepsItsPlaceUntilItIsWritten() =
        runTest {
            val oneTooMany = CountDownLatch(5)
            var written = 0
            val source =
                WahyTafsirSource(bundled) { _, number ->
                    oneTooMany.countDown()
                    whole(number)
                }
            // On several threads, as in the app: a disk slower than the network must not let the texts pile up.
            withContext(Dispatchers.IO) {
                source.copyTo("samani", target.path) {
                    // The first comes alone, so four are asked for while the second is written.
                    written++
                    if (written == 2) assertFalse(oneTooMany.await(200, TimeUnit.MILLISECONDS))
                }
            }
        }

    @Test
    fun anOutageCostsNothingThatHasArrived() =
        runTest {
            val arrived = mutableListOf<Int>()
            var outageEnds: Long? = null
            val progress = mutableListOf<Float>()
            val source =
                WahyTafsirSource(bundled) { _, number ->
                    delay(100)
                    if (arrived.size == 100 && outageEnds == null) outageEnds = testScheduler.currentTime + 20_000
                    if (testScheduler.currentTime < (outageEnds ?: 0)) throw UnansweredException("cut")
                    arrived += number
                    whole(number)
                }
            source.copyTo("samani", target.path, progress::add)
            assertEquals((1..TOTAL_SURAHS).toList(), arrived.sorted())
            // 2, 4, 8 and 16 seconds, once for all that failed together.
            assertTrue(testScheduler.currentTime < 30_000 + 114 * 100 / 2)
            assertEquals(progress.sorted(), progress)
            BundledSQLiteDriver().open(target.path).use { db ->
                assertNull(db.downloadedTafsirProblem("samani", thorough = true))
            }
        }

    @Test
    fun aConnectionThatStaysAwayEndsTheDownloadAndSoonerBeforeAnythingArrived() =
        runTest {
            suspend fun failsAfter(arriving: Int): Long {
                val start = testScheduler.currentTime
                val source =
                    WahyTafsirSource(bundled) { _, number ->
                        if (number <=
                            arriving
                        ) {
                            whole(number)
                        } else {
                            throw UnansweredException("cut")
                        }
                    }
                val failure = assertFailsWith<TafsirOperationException> { source.copyTo("samani", target.path) {} }
                assertEquals(TafsirOperationException.Reason.Network, failure.reason)
                target.delete()
                return testScheduler.currentTime - start
            }
            assertTrue(failsAfter(arriving = 0) < failsAfter(arriving = 50))
        }

    @Test
    fun aServerThatWantsOneRequestAtATimeGetsThatAndTheRestItAsksFor() =
        runTest {
            var running = 0
            var refused = 0
            var quietUntil = 0L
            val source =
                WahyTafsirSource(bundled, testTimeSource) { _, number ->
                    assertTrue(testScheduler.currentTime >= quietUntil)
                    if (running > 0) {
                        refused++
                        // A refusal takes its time too, so the other request is on its way before the first is known.
                        delay(50)
                        quietUntil = testScheduler.currentTime + 10_000
                        throw UnansweredException("429", wait = 10.seconds, isRefusal = true)
                    }
                    running++
                    delay(100)
                    running--
                    whole(number)
                }
            source.copyTo("samani", target.path) {}
            assertEquals(2, refused)
            // Both that were refused wait at the same time.
            assertTrue(testScheduler.currentTime < 114 * 100 + 15_000)
            BundledSQLiteDriver().open(target.path).use { db ->
                assertNull(db.downloadedTafsirProblem("samani", thorough = true))
            }
        }

    @Test
    fun aRefusalCountsForAllAlsoWhenTheConnectionLostBesideItIsBack() =
        runTest {
            suspend fun download(wait: Duration): List<Long> {
                val times = mutableListOf<Long>()
                val firstTry = mutableSetOf(2, 3)
                val source =
                    WahyTafsirSource(bundled, testTimeSource) { _, number ->
                        times += testScheduler.currentTime
                        // The refusal is the later one, so the surah that was cut is already waiting for its turn.
                        delay(if (number == 3) 200 else 100)
                        if (firstTry.remove(number)) {
                            throw if (number == 2) {
                                UnansweredException("cut")
                            } else {
                                UnansweredException("429", wait = wait, isRefusal = true)
                            }
                        }
                        whole(number)
                    }
                source.copyTo("samani", target.path) {}
                return times
            }
            val times = download(20.seconds)
            // The first alone, then three. The one refused says so at 300 ms.
            assertEquals(listOf(0L, 100L, 100L, 100L), times.take(4))
            assertEquals(20_300L, times[4])
            // The refused surah pauses in its turn as well, though another has arrived.
            assertTrue(times.zipWithNext().drop(4).any { (one, next) -> next - one >= 2_000 })
            target.delete()
            assertFailsWith<TafsirOperationException> { download(1.hours) }
        }

    @Test
    fun aServerThatWantsMoreTimeThanAReaderHasIsLeftAlone() =
        runTest {
            val asked = mutableListOf<Int>()
            val source =
                WahyTafsirSource(bundled) { _, number ->
                    asked += number
                    if (number <
                        50
                    ) {
                        whole(number)
                    } else {
                        throw UnansweredException("503", wait = 1.hours, isRefusal = true)
                    }
                }
            val failure = assertFailsWith<TafsirOperationException> { source.copyTo("samani", target.path) {} }
            assertEquals(TafsirOperationException.Reason.Network, failure.reason)
            assertEquals(asked.distinct(), asked)
        }

    @Test
    fun aFullDiskIsReportedAsOneAndStopsTheRequests() =
        runTest {
            var asked = 0
            val source =
                WahyTafsirSource(bundled) { _, number ->
                    asked++
                    delay(100)
                    whole(number)
                }
            assertFailsWith<TafsirFileException> {
                source.copyTo("samani", target.path) { if (it > 0.1f) throw SQLiteException("disk full (test)") }
            }
            val before = asked
            testScheduler.advanceUntilIdle()
            assertEquals(before, asked)
            assertTrue(asked < 20)
        }

    @Test
    fun aRefusalOrACancellationStopsEveryRequest() =
        runTest {
            var asked = 0
            var stopped = 0
            val waiting =
                WahyTafsirSource(bundled) { _, number ->
                    if (number == 1) return@WahyTafsirSource whole(1)
                    asked++
                    try {
                        awaitCancellation()
                    } finally {
                        stopped++
                    }
                }
            val download = launch { waiting.copyTo("samani", target.path) {} }
            runCurrent()
            assertTrue(asked > 1)
            download.cancelAndJoin()
            assertEquals(asked, stopped)
            target.delete()

            val refused = TafsirOperationException(TafsirOperationException.Reason.Network, "refused (test)")
            asked = 0
            stopped = 0
            val refusing =
                WahyTafsirSource(bundled) { _, number ->
                    if (number == 1) return@WahyTafsirSource whole(1)
                    asked++
                    if (number == 3) throw refused
                    try {
                        awaitCancellation()
                    } finally {
                        stopped++
                    }
                }
            assertFailsWith<TafsirOperationException> { refusing.copyTo("samani", target.path) {} }
            assertEquals(asked - 1, stopped)
        }

    @Test
    fun aSurahWithoutTextIsFineOnlyInABookThatLeavesAyahsOut() =
        runTest {
            val source = WahyTafsirSource(bundled) { _, number -> if (number == 2) "{}" else whole(number) }
            source.copyTo("siraj-ghareeb", target.path) {}
            BundledSQLiteDriver().open(target.path).use { db ->
                assertNull(db.loadDownloadedTafsirText(AyahKey(2, 1)))
                assertEquals("passage 3", db.loadDownloadedTafsirText(AyahKey(3, 200)))
            }
            target.delete()
            val failure = assertFailsWith<TafsirOperationException> { source.copyTo("jalalayn", target.path) {} }
            assertEquals(TafsirOperationException.Reason.InvalidFile, failure.reason)
        }

    /** A real server on this machine: no fake client cuts an answer the way a socket does. */
    @Test
    fun onlyAFailureThatMayPassIsWorthAnotherRequest() =
        runTest {
            val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
            server.createContext("/") { exchange ->
                when (
                    val status =
                        exchange.requestURI.path
                            .substringAfterLast('/')
                            .toInt()
                ) {
                    // Cut halfway: less than it promised.
                    1 -> {
                        exchange.sendResponseHeaders(200, 100)
                        exchange.responseBody.write(ByteArray(50) { ' '.code.toByte() })
                    }

                    // Until a moment, not for a time.
                    502 -> {
                        val until = ZonedDateTime.now(ZoneOffset.UTC).plusSeconds(3_600)
                        exchange.responseHeaders.add("Retry-After", DateTimeFormatter.RFC_1123_DATE_TIME.format(until))
                        exchange.sendResponseHeaders(status, -1)
                    }

                    200 -> {
                        exchange.sendResponseHeaders(200, 2)
                        exchange.responseBody.write("{}".toByteArray())
                    }

                    else -> {
                        if (status == 429 || status == 503) exchange.responseHeaders.add("Retry-After", "30")
                        exchange.sendResponseHeaders(status, -1)
                    }
                }
                exchange.close()
            }
            server.start()
            val http = HttpClient()
            try {
                val host = "http://localhost:${server.address.port}"
                assertEquals("{}", fetchSurah(207, 200, http, host))
                for ((passing, wait) in mapOf(1 to 0, 429 to 30, 500 to 0, 503 to 30)) {
                    val failure =
                        assertFailsWith<UnansweredException>("$passing") { fetchSurah(207, passing, http, host) }
                    assertEquals(wait.seconds, failure.wait, "$passing")
                }
                val dated = assertFailsWith<UnansweredException> { fetchSurah(207, 502, http, host) }
                assertTrue(dated.wait in 3_590.seconds..3_610.seconds, "${dated.wait}")
                assertFailsWith<TafsirOperationException> { fetchSurah(207, 404, http, host) }
            } finally {
                http.close()
                server.stop(0)
            }
            // No connection at all.
            HttpClient().use { away ->
                assertFailsWith<UnansweredException> {
                    fetchSurah(
                        207,
                        200,
                        away,
                        "http://localhost:${server.address.port}",
                    )
                }
            }
        }
}
