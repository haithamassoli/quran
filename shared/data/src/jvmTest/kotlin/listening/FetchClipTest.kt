package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.data.inFolder
import com.haithamassoli.aywabayan.data.network.UnansweredException
import com.haithamassoli.aywabayan.data.network.streamingClient
import com.haithamassoli.aywabayan.data.study.TafsirFileException
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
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
import kotlin.test.assertTrue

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
            assertFailsWith<IOException> { fetchClip(url, http) }
            http.close()
        }

    @Test
    fun onlyAClipThatMayStillComeIsWorthAskingForAgain() =
        inFolder {
            val http = streamingClient(stallMillis = 1_000, retries = 0)
            answer = { send(end = 1_000) }
            assertFailsWith<UnansweredException> { fetchClip(url, http) }
            answer = { sendResponseHeaders(503, -1) }
            assertFailsWith<UnansweredException> { fetchClip(url, http) }
            // A missing file, and the login page of a hotel.
            answer = { sendResponseHeaders(404, -1) }
            assertFalse(assertFailsWith<IOException> { fetchClip(url, http) } is UnansweredException)
            answer = {
                sendResponseHeaders(200, 6)
                responseBody.write("<html>".encodeToByteArray())
            }
            assertFalse(assertFailsWith<IOException> { fetchClip(url, http) } is UnansweredException)
            http.close()
        }
}
