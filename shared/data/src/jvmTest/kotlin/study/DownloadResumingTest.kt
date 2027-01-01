package com.haithamassoli.aywabayan.data.study

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toOkioPath
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A real server on this machine that drops connections, which no fake client does the way a socket does. */
class DownloadResumingTest {
    private val file = ByteArray(3_000_000) { (it * 31 / 7).toByte() }
    private val target = File(TafsirFixtures.directory(), "book.gz")
    private val ranges = CopyOnWriteArrayList<String?>()
    private val conditions = CopyOnWriteArrayList<String?>()
    private var answer: HttpExchange.(attempt: Int) -> Unit = { sendFrom(0) }
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            createContext("/") { exchange ->
                ranges += exchange.requestHeaders.getFirst("Range")
                conditions += exchange.requestHeaders.getFirst("If-Range")
                // Each cut waits for bytes of its own answer, not for those of an earlier one.
                arrived.drainPermits()
                exchange.answer(ranges.size)
            }
            start()
        }
    private val http = HttpClient()
    private val arrived = Semaphore(0)

    @AfterTest
    fun stop() {
        http.close()
        server.stop(0)
    }

    /** Sends the file from [start], closing the connection at [end], short of the promised length. */
    private fun HttpExchange.sendFrom(
        start: Int,
        end: Int = file.size,
        version: String = "Mon, 01 Jun 2026 10:00:00 GMT",
        size: Int = file.size,
    ) {
        responseHeaders.add("Last-Modified", version)
        if (start > 0) responseHeaders.add("Content-Range", "bytes $start-${size - 1}/$size")
        sendResponseHeaders(if (start > 0) 206 else 200, (file.size - start).toLong())
        responseBody.write(file, start, end - start)
        responseBody.flush()
        if (end < file.size) {
            // The connection drops once some of it is on the disk; closing at once could lose all of it on the way.
            arrived.tryAcquire(10, TimeUnit.SECONDS)
        }
        close()
    }

    private suspend fun download() =
        downloadResuming(
            "http://localhost:${server.address.port}/",
            target.toOkioPath(),
            { arrived.release() },
            http,
        ) == Outcome.Whole

    @Test
    fun aDroppedDownloadGoesOnWhereItStopped() =
        runTest {
            answer = { attempt -> if (attempt == 1) sendFrom(0, end = 1_000_000) else sendFrom(startOfRange()) }
            assertTrue(download())
            assertContentEquals(file, target.readBytes())
            assertEquals(2, ranges.size)
            assertTrue(startOf(ranges[1]) in 1..1_000_000)
        }

    @Test
    fun aFileReplacedMeanwhileIsDownloadedWhole() =
        runTest {
            val old = "Mon, 01 Jun 2026 10:00:00 GMT"
            val new = "Tue, 02 Jun 2026 10:00:00 GMT"
            answer = { attempt ->
                // As servers do: the rest of the file only to who has the beginning of this very version.
                val isCurrent = requestHeaders.getFirst("If-Range").let { it == null || it == new }
                when {
                    attempt == 1 -> sendFrom(0, end = 1_000_000, version = old)
                    isCurrent -> sendFrom(startOfRange(), version = new)
                    else -> sendFrom(0, version = new)
                }
            }
            download()
            assertEquals(file.size.toLong(), target.length())
            assertEquals(listOf(null, old), conditions)
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aServerInTroubleIsAskedAgain() =
        runTest {
            answer = { attempt ->
                if (attempt < 3) {
                    sendResponseHeaders(503, -1)
                    close()
                } else {
                    sendFrom(0)
                }
            }
            assertTrue(download())
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun itGivesUpOnAMissingFileAtOnceAndOnADeadServerAfterAFewAttempts() =
        runTest {
            answer = {
                sendResponseHeaders(404, -1)
                close()
            }
            assertFalse(download())
            assertEquals(1, ranges.size)
            answer = { close() }
            assertFalse(download())
        }

    /** One call as a surah is downloaded; the next one goes on from what this one left. */
    private suspend fun keep(accepts: (ByteArray) -> Boolean = { true }) =
        downloadResuming(
            "http://localhost:${server.address.port}/",
            target.toOkioPath(),
            { arrived.release() },
            http,
            keep = true,
            accepts = accepts,
        ) == Outcome.Whole

    /** Leaves the first part of the file, as after a tunnel in which every attempt failed. */
    private suspend fun leaveAPart() {
        answer = { attempt -> if (attempt == 1) sendFrom(0, end = 1_000_000) else close() }
        assertFalse(keep())
        assertTrue(target.length() in 1..1_000_000)
        ranges.clear()
        conditions.clear()
    }

    private fun leftovers() =
        target.parentFile
            .list()
            .orEmpty()
            .toList() - target.name

    @Test
    fun aLaterCallGoesOnFromWhatAnEarlierOneLeft() =
        runTest {
            leaveAPart()
            val had = target.length().toInt()
            answer = { sendFrom(startOfRange()) }
            assertTrue(keep())
            assertEquals(listOf<String?>("bytes=$had-"), ranges.toList())
            assertContentEquals(file, target.readBytes())
            assertEquals(emptyList(), leftovers())
        }

    @Test
    fun aHostThatSendsTheRestOfAnotherVersionIsNotBelieved() =
        runTest {
            leaveAPart()
            // It heeds Range but not If-Range.
            answer = { sendFrom(startOfRange(), version = "Tue, 02 Jun 2026 10:00:00 GMT") }
            assertTrue(keep())
            assertEquals(listOf(true, false), ranges.map { it != null })
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aRestThatBeginsElsewhereIsNotAppended() =
        runTest {
            leaveAPart()
            answer = { attempt -> if (attempt == 1) sendFrom(startOfRange() + 1) else sendFrom(startOfRange()) }
            assertTrue(keep())
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aRestOfALongerFileOfTheSameVersionIsNotAppended() =
        runTest {
            leaveAPart()
            // As when a host compresses the file on the way, or the app asks another host for the surah.
            answer = { attempt -> if (attempt == 1) sendFrom(startOfRange(), size = file.size + 1) else sendFrom(0) }
            assertTrue(keep())
            assertEquals(listOf(true, false), ranges.map { it != null })
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aPartWithoutTheNoteOfItsVersionIsNotGoneOnWith() =
        runTest {
            leaveAPart()
            leftovers().forEach { File(target.parentFile, it).delete() }
            answer = { sendFrom(startOfRange()) }
            assertTrue(keep())
            assertEquals(listOf<String?>(null), ranges.toList())
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aRestSentInPiecesIsWholeOnlyWithTheLastOne() =
        runTest {
            leaveAPart()
            answer = {
                val start = startOfRange()
                val end = minOf(start + 1_500_000, file.size)
                responseHeaders.add("Content-Range", "bytes $start-${end - 1}/${file.size}")
                sendResponseHeaders(206, (end - start).toLong())
                responseBody.write(file, start, end - start)
                close()
            }
            assertTrue(keep())
            assertTrue(ranges.size > 1)
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aHostWithoutRangesIsNotAskedAgainAndAgainAndLeavesNothing() =
        runTest {
            answer = { sendFrom(0, end = 1_000_000) }
            // The first cut does not show yet that there is nothing to go on with.
            assertFalse(keep())
            assertEquals(2, ranges.size)
            assertFalse(target.exists())
            assertEquals(emptyList(), leftovers())
            answer = { sendFrom(0) }
            assertTrue(keep())
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aHostThatNamesAnotherVersionEachTimeIsNotAskedForEver() =
        runTest {
            // More and less in turn: each longer piece looks like progress. The last one only ends a failing test.
            answer = { attempt ->
                val cut = if (attempt % 2 == 0) 2_000_000 else 1_000_000
                sendFrom(0, end = if (attempt < 20) cut else file.size, version = "version $attempt")
            }
            assertFalse(keep())
            assertEquals(2, ranges.size)
            assertEquals(emptyList(), leftovers())
        }

    @Test
    fun aPartDeletedWhileItsRestIsOnTheWayIsNotMadeUpOfTheRestAlone() =
        runTest {
            leaveAPart()
            answer = { attempt ->
                if (attempt == 1) target.delete()
                sendFrom(startOfRange())
            }
            assertFailsWith<TafsirFileException> { keep() }
            assertEquals(1, ranges.size)
        }

    @Test
    fun aPartTheHostHasNoRestOfStartsAgain() =
        runTest {
            leaveAPart()
            answer = {
                if (startOfRange() > 0) {
                    sendResponseHeaders(416, -1)
                    close()
                } else {
                    sendFrom(0)
                }
            }
            assertTrue(keep())
            assertEquals(2, ranges.size)
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aPageInPlaceOfTheFileLeavesThePartAsItWas() =
        runTest {
            leaveAPart()
            val had = target.readBytes()
            answer = {
                val page = "<html>Welcome to our hotel</html>".encodeToByteArray()
                sendResponseHeaders(200, page.size.toLong())
                responseBody.write(page)
                close()
            }
            assertFalse(keep { it[0] == file[0] && it[1] == file[1] })
            assertEquals(1, ranges.size)
            assertContentEquals(had, target.readBytes())
            answer = { sendFrom(startOfRange()) }
            assertTrue(keep { it[0] == file[0] && it[1] == file[1] })
            assertContentEquals(file, target.readBytes())
        }

    @Test
    fun aHostThatNeverAnswersEndsSoonerThanOneThatWasLost() =
        runTest {
            answer = {
                sendResponseHeaders(503, -1)
                close()
            }
            assertFalse(keep())
            assertEquals(3, ranges.size)
            ranges.clear()
            answer = { attempt ->
                if (attempt == 1) {
                    sendFrom(0, end = 1_000_000)
                } else {
                    sendResponseHeaders(503, -1)
                    close()
                }
            }
            assertFalse(keep())
            assertEquals(4, ranges.size)
        }

    private fun HttpExchange.startOfRange() = startOf(requestHeaders.getFirst("Range"))

    private fun startOf(range: String?) = range?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
}
