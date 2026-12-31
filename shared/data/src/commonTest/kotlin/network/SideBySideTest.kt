package com.haithamassoli.aywabayan.data.network

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import okio.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Files numbered from 1 on, each a second on its way, and what the host and the connection do to them. */
@OptIn(ExperimentalCoroutinesApi::class)
class SideBySideTest {
    private val asked = mutableListOf<Int>()
    private val kept = mutableListOf<Int>()
    private var running = 0
    private var most = 0

    /** Fetched and not yet kept: what is in memory. */
    private var held = 0
    private var mostHeld = 0

    private suspend fun fetch(
        file: Int,
        trouble: () -> Exception? = { null },
    ): Int {
        asked += file
        most = maxOf(most, ++running)
        try {
            trouble()?.let { throw it }
            delay(1.seconds)
            trouble()?.let { throw it }
        } finally {
            running--
        }
        mostHeld = maxOf(mostHeld, ++held)
        return file
    }

    private suspend fun keep(file: Int) {
        kept += file
        held--
    }

    private suspend fun TestScope.download(
        files: IntRange,
        requests: SideBySide = SideBySide(atOnce = 3, testTimeSource),
        trouble: () -> Exception? = { null },
    ) = requests.download(files.toList(), find = { null }, { fetch(it, trouble) }) { file, _ -> keep(file) }

    private fun TestScope.cutBetween(
        start: Int,
        end: Int,
    ): () -> Exception? = { UnansweredException("cut").takeIf { currentTime in start * SECOND until end * SECOND } }

    @Test
    fun aFewFilesAreOnTheirWayAtATimeAndNoMoreInMemory() =
        runTest {
            val requests = SideBySide(atOnce = 3, testTimeSource)
            // A slow disk: what has arrived waits for it, and nothing else is asked for meanwhile.
            requests.download((1..9).toList(), find = { null }, { fetch(it) }) { file, _ ->
                delay(10.seconds)
                keep(file)
            }
            assertEquals((1..9).toList(), kept)
            assertEquals(3, most)
            assertEquals(3, mostHeld)
        }

    @Test
    fun twoDownloadsOfOneHostShareItsPlaces() =
        runTest {
            val requests = SideBySide(atOnce = 3, testTimeSource)
            val first = launch { download(1..9, requests) }
            download(11..19, requests)
            first.join()
            assertEquals(18, kept.size)
            assertEquals(3, most)
        }

    @Test
    fun aDownloadGoesOnAfterHalfAMinuteWithoutAConnectionAsFastAsBefore() =
        runTest {
            download(1..60, trouble = cutBetween(5, 35))
            assertEquals((1..60).toList(), kept.sorted())
            // Three broke off, and one of them alone asked whether the connection was back.
            assertTrue(asked.size <= 60 + 3 + 5, "${asked.size} requests")
            // 60 files are 20 s side by side and would be 60 s in a row.
            assertTrue(currentTime < 70 * SECOND, "$currentTime ms")
        }

    @Test
    fun aConnectionThatStaysAwayIsReportedAndOnlySoonWhenNothingHasArrived() =
        runTest {
            assertFailsWith<UnansweredException> { download(1..60, trouble = cutBetween(5, 9_999)) }
            assertEquals(12, kept.size)
            assertTrue(currentTime in 45 * SECOND..60 * SECOND, "$currentTime ms")

            val begun = currentTime
            assertFailsWith<UnansweredException> { download(61..90, trouble = { UnansweredException("offline") }) }
            assertTrue(currentTime - begun < 10 * SECOND, "${currentTime - begun} ms")
        }

    @Test
    fun aServerThatRefusesIsAskedForOneAtATimeAndNotBeforeItSaid() =
        runTest {
            val times = mutableListOf<Long>()
            val requests = SideBySide(atOnce = 3, testTimeSource)
            // It answers one at a time.
            requests.download((1..12).toList(), find = { null }, { file ->
                times += currentTime
                if (running > 0) throw UnansweredException("429", wait = 20.seconds, isRefusal = true)
                fetch(file)
            }) { file, _ -> keep(file) }
            assertEquals((1..12).toList(), kept.sorted())
            assertEquals(12 + 1, times.size, "it was asked too much again")
            assertEquals(listOf(0L, 0L, 20 * SECOND), times.take(3))
        }

    @Test
    fun aServerThatWantsALongPauseIsLeftAlone() =
        runTest {
            val wait = { UnansweredException("503", wait = 3_600.seconds, isRefusal = true).takeIf { kept.size >= 6 } }
            assertFailsWith<UnansweredException> { download(1..60, trouble = wait) }
            assertTrue(currentTime < 10 * SECOND, "$currentTime ms")
        }

    @Test
    fun aRefusalCountsAlsoWhenTheConnectionLostBesideItIsBack() =
        runTest {
            suspend fun secondAskedAt(wait: Duration): List<Long> {
                val begun = currentTime
                val times = mutableListOf<Long>()
                val firstTry = mutableSetOf(1, 2)
                SideBySide(atOnce = 2, testTimeSource).download(listOf(1, 2), find = { null }, { file ->
                    if (file == 2) times += currentTime - begun
                    delay(1.seconds)
                    if (firstTry.remove(file)) {
                        throw if (file ==
                            1
                        ) {
                            UnansweredException("cut")
                        } else {
                            UnansweredException("429", null, wait, true)
                        }
                    }
                    file
                }) { _, _ -> }
                return times
            }
            // The first file is back after 4 s, and the second waits from then on.
            assertEquals(listOf(0L, 24 * SECOND), secondAskedAt(20.seconds))
            assertFailsWith<UnansweredException> { secondAskedAt(3_600.seconds) }
        }

    @Test
    fun aHostThatBreaksOffWhateverComesSideBySideIsSlowAndNoSlower() =
        runTest {
            val cut = { UnansweredException("reset").takeIf { running > 1 } }
            download(1..60, trouble = cut)
            assertEquals((1..60).toList(), kept.sorted())
            // One after another they take 60 s.
            assertTrue(currentTime < 60 * SECOND + 20 * SECOND, "$currentTime ms")
            // It is tried side by side a few times, not all the way.
            assertTrue(asked.size < 60 + 10, "${asked.size} requests")
        }

    @Test
    fun whatTheReaderOpensGoesFirst() =
        runTest {
            val requests = SideBySide(atOnce = 3, testTimeSource)
            val download = launch { download(1..60, requests) }
            advanceTimeBy(2_500)
            val page = CompletableDeferred<Int>()
            val opened = launch { runCatching { requests.ahead { page.await() } } }
            runCurrent()
            val before = asked.size
            advanceTimeBy(5_000)
            assertEquals(before, asked.size, "the download took of the connection the reader waits for")
            // Also when it fails.
            page.completeExceptionally(IOException("gone"))
            opened.join()
            download.join()
            assertEquals(60, kept.size)
        }

    @Test
    fun aStoppedDownloadStopsAllOfItsRequestsAndKeepsNothingMore() =
        runTest {
            val requests = SideBySide(atOnce = 3, testTimeSource)
            val gate = CompletableDeferred<Unit>()
            val download =
                launch {
                    requests.download((1..60).toList(), find = { null }, { fetch(it) }) { file, _ ->
                        // Written whatever happens, as a file is.
                        kept += file
                        if (file == 4) gate.await()
                    }
                }
            advanceTimeBy(2_500)
            download.cancelAndJoin()
            assertEquals(0, running)
            assertEquals(listOf(1, 2, 3, 4), kept)
            advanceTimeBy(100_000)
            assertEquals(6, asked.size)
            // The next one finds the places free.
            download(4..60, requests)
            assertEquals((1..60).toSet(), kept.toSet())
        }

    @Test
    fun aFileThatArrivesAsTheDownloadIsStoppedIsNotKept() =
        runTest {
            val requests = SideBySide(atOnce = 3, testTimeSource)
            val download = Job()
            launch(download) {
                requests.download((1..60).toList(), find = { null }, { file ->
                    delay(1.seconds)
                    if (file == 4) download.cancel()
                    file
                }) { file, _ -> kept += file }
            }
            download.join()
            assertEquals(listOf(1, 2, 3), kept)
        }

    @Test
    fun whatAskingAgainDoesNotChangeEndsTheDownloadAtOnce() =
        runTest {
            val requests = SideBySide(atOnce = 3, testTimeSource)
            assertFailsWith<IllegalStateException> {
                requests.download((1..60).toList(), find = { null }, { file ->
                    check(file != 5) { "404" }
                    fetch(file)
                }) { file, _ -> keep(file) }
            }
            assertEquals(0, running)
            // So does a full disk.
            assertFailsWith<IOException> {
                requests.download(
                    (61..90).toList(),
                    find = { null },
                    { fetch(it) },
                ) { _, _ -> throw IOException("full") }
            }
            assertEquals(0, running)
            assertTrue(currentTime < 5 * SECOND, "$currentTime ms")
            assertTrue(asked.size < 12, "$asked")
        }
}

private const val SECOND = 1_000L
