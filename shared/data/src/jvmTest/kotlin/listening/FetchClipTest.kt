package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.data.inFolder
import com.haithamassoli.aywabayan.data.network.UnansweredException
import com.haithamassoli.aywabayan.data.network.streamingClient
import com.haithamassoli.aywabayan.data.study.TafsirFileException
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.testTimeSource
import kotlinx.coroutines.withContext
import okio.IOException
import okio.Path.Companion.toOkioPath
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertIsNot
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** What is left on the disk after a surah that was cut, stopped or refused, and how long a clip may take. */
class FetchClipTest {
    private val audio = "ID3".encodeToByteArray() + ByteArray(300_000) { (it * 31 / 7).toByte() }
    private val ranges = CopyOnWriteArrayList<String?>()
    private var answer: HttpExchange.() -> Unit = { send() }
    private val threads = Executors.newCachedThreadPool()
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            executor = threads
            createContext("/") { exchange ->
                ranges += exchange.requestHeaders.getFirst("Range")
                exchange.use { runCatching { it.answer() } }
            }
            start()
        }
    private val url = "http://localhost:${server.address.port}/002.mp3"

    @AfterTest
    fun stop() {
        server.stop(0)
        threads.shutdownNow()
    }

    private fun HttpExchange.use(block: (HttpExchange) -> Unit) =
        try {
            block(this)
        } finally {
            close()
        }

    private fun HttpExchange.send(
        start: Int = 0,
        end: Int = audio.size,
    ) {
        responseHeaders.add("Last-Modified", "Mon, 01 Jun 2026 10:00:00 GMT")
        if (start > 0) responseHeaders.add("Content-Range", "bytes $start-${audio.size - 1}/${audio.size}")
        sendResponseHeaders(if (start > 0) 206 else 200, (audio.size - start).toLong())
        responseBody.write(audio, start, end - start)
        responseBody.flush()
    }

    private fun HttpExchange.startOfRange() =
        requestHeaders
            .getFirst("Range")
            ?.removePrefix("bytes=")
            ?.removeSuffix("-")
            ?.toInt() ?: 0

    @Test
    fun aSurahThatWasCutAppearsOnlyOnceItIsWhole() =
        inFolder { root ->
            val target = File(root, "maher/2.mp3")
            val cut = CompletableDeferred<Unit>()
            answer = {
                if (startOfRange() == 0) {
                    send(end = 200_000)
                    while (!cut.isCompleted) Thread.sleep(5)
                }
            }
            assertFailsWith<IOException> { fetchFile(url, target.toOkioPath()) { cut.complete(Unit) } }
            assertFalse(target.exists())
            assertTrue(File(root, "maher/2.mp3.part").length() > 0)
            answer = { send(startOfRange()) }
            val progress = mutableListOf<Float>()
            fetchFile(url, target.toOkioPath()) { progress += it }
            assertTrue(ranges.last() != null)
            assertContentEquals(audio, target.readBytes())
            assertEquals(1f, progress.last())
            assertEquals(listOf("2.mp3"), target.parentFile.list()?.toList())
        }

    @Test
    fun aSurahTheReaderStopsLeavesNothing() =
        inFolder { root ->
            val target = File(root, "2.mp3")
            val arrived = CompletableDeferred<Unit>()
            val download =
                launch {
                    fetchFile(url, target.toOkioPath()) {
                        arrived.complete(Unit)
                        awaitCancellation()
                    }
                }
            arrived.await()
            assertTrue(File(root, "2.mp3.part").exists())
            download.cancelAndJoin()
            assertEquals(emptyList(), root.list()?.toList())
        }

    @Test
    fun aSurahTheDiskRefusesLeavesNothing() =
        inFolder { root ->
            // The note of the version cannot be written over a folder with something in it, as good as a full disk.
            val note = File(root, "2.mp3.part.version/x").apply { parentFile.mkdirs() }.apply { writeText("") }
            File(root, "2.mp3.part").writeBytes(audio.copyOf(1_000))
            assertFailsWith<TafsirFileException> { fetchFile(url, File(root, "2.mp3").toOkioPath()) {} }
            note.delete()
            assertEquals(listOf(note.parentFile.name), root.list()?.toList())
        }

    @Test
    fun aSlowClipArrivesWholeAndASilentOneEnds() =
        inFolder {
            val http = streamingClient(stallMillis = 1_000, retries = 0)
            // Longer than the limit in all, but never without a byte for that long.
            answer = {
                sendResponseHeaders(200, audio.size.toLong())
                audio.asList().chunked(audio.size / 6).forEach {
                    responseBody.write(it.toByteArray())
                    responseBody.flush()
                    Thread.sleep(300)
                }
            }
            assertContentEquals(audio, fetchClip(url, http))
            answer = {
                send(end = 1_000)
                Thread.sleep(20_000)
            }
            assertFailsWith<IOException> {
                ClipTransfer(
                    http,
                    url,
                    { it.isHeard = true },
                    patience = Duration.ZERO,
                    headStart = Duration.ZERO,
                ).fetch()
            }
            http.close()
        }

    /** On the clock of the test, or the pauses would pass at once and the patience never. */
    private suspend fun TestScope.fetchUnheard(): Result<ByteArray> {
        ranges.clear()
        val http = streamingClient(stallMillis = 1_000, retries = 0)
        return runCatching { ClipTransfer(http, url, null, clock = testTimeSource).fetch() }.also { http.close() }
    }

    @Test
    fun onlyAClipThatMayStillComeIsWorthAskingForAgain() =
        inFolder {
            answer = { send(end = 1_000) }
            assertIs<UnansweredException>(fetchUnheard().exceptionOrNull())
            answer = {}
            assertIs<UnansweredException>(fetchUnheard().exceptionOrNull())
            // A missing file, and the login page of a hotel.
            answer = { sendResponseHeaders(404, -1) }
            assertIsNot<UnansweredException>(assertNotNull(fetchUnheard().exceptionOrNull()))
            answer = {
                sendResponseHeaders(200, 6)
                responseBody.write("<html>".encodeToByteArray())
            }
            assertIsNot<UnansweredException>(assertNotNull(fetchUnheard().exceptionOrNull()))
        }

    @Test
    fun aServerThatRefusesAClipIsLeftAloneForAsLongAsItSays() =
        inFolder {
            fun HttpExchange.refuse(
                status: Int,
                seconds: Int,
            ) {
                responseHeaders.add("Retry-After", "$seconds")
                sendResponseHeaders(status, -1)
            }
            for (status in listOf(429, 503)) {
                answer = { if (ranges.size == 1) refuse(status, seconds = 7) else send() }
                val start = testTimeSource.markNow()
                assertContentEquals(audio, fetchUnheard().getOrThrow())
                assertTrue(start.elapsedNow() >= 7.seconds, "$status: ${start.elapsedNow()}")

                // Too long for a listener. A download waits, and has to know for how long.
                answer = { refuse(status, seconds = 45) }
                val refusal = assertIs<UnansweredException>(fetchUnheard().exceptionOrNull())
                assertEquals(45.seconds, refusal.wait)
                assertTrue(refusal.isRefusal)
                assertEquals(1, ranges.size)
            }
        }

    private val arriving = CopyOnWriteArrayList<ArrivingAudio>()

    /** Sends a part of [file], and cuts the connection once all of it was received: the client drops what it had not. */
    private fun HttpExchange.sendPart(file: ByteArray = audio) {
        responseHeaders.add("Last-Modified", "Mon, 01 Jun 2026 10:00:00 GMT")
        sendResponseHeaders(200, file.size.toLong())
        responseBody.write(file, 0, PART)
        responseBody.flush()
        while (arriving.none { it.arrival.value.bytes == PART }) Thread.sleep(5)
    }

    /**
     * Fetches the clip, and keeps in [arriving] what could be heard before it was whole. Its patience and its pauses
     * run on the clock of the test: with one of them on the real one it would ask thousands of times.
     */
    private suspend fun TestScope.arrive(
        patience: Duration = 5.seconds,
        clock: TimeSource = testTimeSource,
    ): Result<ByteArray> {
        arriving.clear()
        val http = streamingClient(stallMillis = 2_000, retries = 0)
        val result =
            runCatching {
                val hear: suspend (ArrivingAudio) -> Unit = {
                    assertFalse(it.whole)
                    it.isHeard = true
                    arriving += it
                }
                ClipTransfer(http, url, hear, patience, headStart = Duration.ZERO, clock).fetch()
            }
        http.close()
        return result
    }

    @Test
    fun aClipThatWasCutGoesOnWithTheRest() =
        inFolder {
            answer = { if (startOfRange() == 0) sendPart() else send(startOfRange()) }
            val result = arrive()
            assertContentEquals(audio, result.getOrThrow())
            // One sound from its start to its end, and only what was missing is fetched.
            assertContentEquals(audio, arriving.single().run { read(0, length) })
            assertEquals(listOf(null, "bytes=$PART-"), ranges.toList())

            // A line that fell silent is noticed only when the patience is over: a new one is still tried.
            assertContentEquals(audio, arrive(patience = Duration.ZERO, clock = TimeSource.Monotonic).getOrThrow())
        }

    @Test
    fun aClipThatNobodyHearsYetGoesOnAfterAShortCutAndIsGivenUpSooner() =
        inFolder {
            val http = streamingClient(stallMillis = 2_000, retries = 0)

            suspend fun wait(onArriving: (suspend (ArrivingAudio) -> Unit)?): Pair<Duration, Result<ByteArray>> {
                ranges.clear()
                val start = testTimeSource.markNow()
                val result =
                    runCatching {
                        ClipTransfer(
                            http,
                            url,
                            onArriving,
                            headStart = Duration.ZERO,
                            clock = testTimeSource,
                        ).fetch()
                    }
                return start.elapsedNow() to result
            }

            fun HttpExchange.sendStart() {
                responseHeaders.add("Last-Modified", "Mon, 01 Jun 2026 10:00:00 GMT")
                sendResponseHeaders(200, audio.size.toLong())
                responseBody.write(audio, 0, PART)
                responseBody.flush()
                // Long enough for the client to have some of it before the line is cut.
                Thread.sleep(1_000)
            }
            answer = { if (startOfRange() == 0) sendStart() }
            val (silence, _) = wait(null)
            assertTrue(silence in 10.seconds..15.seconds, "$silence")
            // Offered to a player that does not begin with it, it is not heard either.
            val (offered, _) = wait {}
            assertTrue(offered in 10.seconds..15.seconds, "$offered")
            val (heard, _) = wait { it.isHeard = true }
            assertTrue(heard in 30.seconds..35.seconds, "$heard")

            // Away for six seconds.
            answer = {
                if (startOfRange() == 0) {
                    sendStart()
                } else if (ranges.size > 3) {
                    send(startOfRange())
                }
            }
            assertContentEquals(audio, wait(null).second.getOrThrow())
            http.close()
        }

    @Test
    fun aHostWithoutRangesBeginsAgainUnderTheListener() =
        inFolder {
            fun HttpExchange.sendAll(file: ByteArray) {
                sendResponseHeaders(200, file.size.toLong())
                responseBody.write(file)
            }
            answer = { if (ranges.size == 1) sendPart() else sendAll(audio) }
            val result = arrive()
            assertContentEquals(audio, result.getOrThrow())
            assertEquals(1, arriving.size)

            // Another recording in its place is not spliced to what was heard, nor is a shorter one taken for all of it.
            for (other in listOf(audio.copyOf().also { it[100_000]++ }, audio.copyOf(PART + 50_000))) {
                ranges.clear()
                answer = { if (ranges.size == 1) sendPart() else sendAll(other) }
                assertTrue(arrive().isFailure)
                assertTrue(
                    arriving
                        .single()
                        .arrival.value.failed,
                )
            }
        }

    /** A length that ends where a read does: the first one could be taken for all of the second. */
    @Test
    fun aLongerRecordingWithTheSameStartIsNotKeptWithoutItsEnd() =
        inFolder {
            val short = audio.copyOf(PART)
            // The host says how long the second one is, and then does not.
            for (length in listOf(audio.size.toLong(), 0L)) {
                ranges.clear()
                answer = {
                    val isFirst = ranges.size == 1
                    sendResponseHeaders(200, if (isFirst) short.size.toLong() else length)
                    responseBody.write(audio, 0, if (isFirst) PART / 2 else PART)
                    responseBody.flush()
                    // Long enough for the client to have read what came by itself.
                    Thread.sleep(300)
                    if (!isFirst) responseBody.write(audio, PART, audio.size - PART)
                }
                assertTrue(arrive().isFailure)
                assertEquals(2, ranges.size)
            }
        }

    @Test
    fun anotherRecordingThatIsCutTooIsNotJoinedToTheFirst() =
        inFolder {
            // The same start, and then other sound.
            val other = ByteArray(audio.size) { if (it < PART / 2) audio[it] else (audio[it] + 1).toByte() }
            answer = {
                val isRest = requestHeaders.getFirst("If-Range") == "\"other\""
                when {
                    ranges.size == 1 -> {
                        sendPart()
                    }

                    isRest -> {
                        val start = startOfRange()
                        responseHeaders.add("ETag", "\"other\"")
                        responseHeaders.add("Content-Range", "bytes $start-${other.size - 1}/${other.size}")
                        sendResponseHeaders(206, (other.size - start).toLong())
                        responseBody.write(other, start, other.size - start)
                    }

                    else -> {
                        responseHeaders.add("ETag", "\"other\"")
                        sendResponseHeaders(200, other.size.toLong())
                        responseBody.write(other, 0, if (ranges.size == 2) PART / 4 else other.size)
                        responseBody.flush()
                        // Long enough for the client to have some of it before the line is cut.
                        Thread.sleep(100)
                    }
                }
            }
            assertTrue(arrive().isFailure)
            assertEquals(3, ranges.size)
        }

    @Test
    fun aClipThatBreaksOffForGoodEndsForWhoHearsItToo() =
        inFolder {
            answer = { if (startOfRange() == 0) sendPart() }
            val result = arrive(patience = Duration.ZERO)
            assertTrue(result.isFailure)
            assertEquals(ArrivingAudio.Arrival(PART, failed = true), arriving.single().arrival.value)
        }

    /** A burst within the head start and then nothing: no later byte is needed to see that the wait is a long one. */
    @Test
    fun aClipWhoseRestIsLateIsHeardOnceTheHeadStartIsOver() =
        inFolder {
            val http = streamingClient(stallMillis = 2_000, retries = 0)
            answer = {
                sendPart()
                responseBody.write(audio, PART, audio.size - PART)
            }
            val transfer = ClipTransfer(http, url, { arriving += it }, headStart = 300.milliseconds)
            assertContentEquals(audio, withContext(Dispatchers.IO) { transfer.fetch() })
            assertEquals(1, arriving.size)
            assertEquals(1, ranges.size)
            http.close()
        }

    @Test
    fun aClipThatIsHereAtOnceIsOnlyReturned() =
        inFolder {
            val http = streamingClient(stallMillis = 2_000, retries = 0)
            var offers = 0
            // On the real clock: that of the test would pass the head start at once.
            withContext(Dispatchers.IO) {
                assertContentEquals(audio, ClipTransfer(http, url, { offers++ }, headStart = 10.seconds).fetch())
            }
            // Nor is one that took longer, but came in one piece.
            val short = audio.copyOf(100)
            answer = {
                sendResponseHeaders(200, short.size.toLong())
                responseBody.write(short)
            }
            assertContentEquals(short, ClipTransfer(http, url, { offers++ }, headStart = Duration.ZERO).fetch())
            assertEquals(0, offers)
            http.close()
        }

    @Test
    fun anErrorPageIsNeitherHeardNorAskedForAgain() =
        inFolder {
            val page = "<html>".encodeToByteArray() + ByteArray(100_000)
            answer = {
                sendResponseHeaders(200, page.size.toLong())
                responseBody.write(page)
            }
            val result = arrive()
            assertTrue(result.isFailure)
            assertEquals(0, arriving.size)
            assertEquals(1, ranges.size)
        }

    private companion object {
        /** How much of [audio] comes before a cut. */
        const val PART = 200_000
    }
}
