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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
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
                exchange.answer(ranges.size)
            }
            start()
        }
    private val http = HttpClient()
    private val arrived = CountDownLatch(1)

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
    ) {
        responseHeaders.add("Last-Modified", version)
        sendResponseHeaders(if (start > 0) 206 else 200, (file.size - start).toLong())
        responseBody.write(file, start, end - start)
        responseBody.flush()
        if (end < file.size) {
            // The connection drops once some of it is on the disk; closing at once could lose all of it on the way.
            arrived.await(10, TimeUnit.SECONDS)
        }
        close()
    }

    private suspend fun download() =
        downloadResuming("http://localhost:${server.address.port}/", target.toOkioPath(), { arrived.countDown() }, http)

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

    private fun HttpExchange.startOfRange() = startOf(requestHeaders.getFirst("Range"))

    private fun startOf(range: String?) = range?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
}
