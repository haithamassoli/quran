package com.haithamassoli.aywabayan.data.recitation

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.toByteString
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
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

/** What the SDK finds in its folder after our download of its model, and who downloads it when ours cannot. */
class FetchTilawaModelTest {
    private val content = ByteArray(3_000_000) { (it * 31 / 7).toByte() }.also { it[0] = 0x08 }
    private val model =
        TilawaModel("models/lite/1/model.onnx", "lite@1/model.onnx", content.size.toLong(), content.sha256())
    private val folder = Files.createTempDirectory("tilawa").toFile()
    private val target = File(folder, model.key)

    /** The byte each request began at. */
    private val starts = CopyOnWriteArrayList<Int>()
    private val arrived = Semaphore(0)
    private var answer: HttpExchange.(start: Int) -> Unit = { send(content, it) }
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            createContext("/") { exchange ->
                val range = exchange.requestHeaders.getFirst("Range")
                starts += range?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
                arrived.drainPermits()
                exchange.answer(starts.last())
            }
            start()
        }
    private val http = HttpClient()

    @AfterTest
    fun stop() {
        http.close()
        server.stop(0)
        folder.deleteRecursively()
    }

    /** Sends [file] from [start]; with an [end] the connection closes there, once some of it has arrived. */
    private fun HttpExchange.send(
        file: ByteArray,
        start: Int = 0,
        end: Int = file.size,
        tag: String = "\"1\"",
    ) {
        responseHeaders.add("ETag", tag)
        if (start > 0) responseHeaders.add("Content-Range", "bytes $start-${file.size - 1}/${file.size}")
        sendResponseHeaders(if (start > 0) 206 else 200, (file.size - start).toLong())
        responseBody.write(file, start, end - start)
        responseBody.flush()
        if (end < file.size) arrived.tryAcquire(10, TimeUnit.SECONDS)
        close()
    }

    private fun HttpExchange.refuse(status: Int) {
        sendResponseHeaders(status, -1)
        close()
    }

    private suspend fun fetch(onProgress: (Float) -> Unit = {}) =
        fetchTilawaModel(folder.path, model, "http://localhost:${server.address.port}/", http) {
            arrived.release()
            onProgress(it)
        }

    private fun files() =
        folder
            .walk()
            .filter { it.isFile }
            .map { it.name }
            .toList()

    /** Leaves the first part, as a take that is cancelled does. */
    private suspend fun leaveAPart() {
        val some = CompletableDeferred<Unit>()
        // Sends no more than that, and stays open: only the cancel can end it.
        answer = {
            responseHeaders.add("ETag", "\"1\"")
            sendResponseHeaders(200, content.size.toLong())
            responseBody.write(content, 0, 1_000_000)
            responseBody.flush()
        }
        coroutineScope {
            val take = launch { fetch { some.complete(Unit) } }
            some.await()
            take.cancelAndJoin()
        }
        assertFalse(target.exists())
        starts.clear()
    }

    @Test
    fun aCutDownloadGoesOnInTheNextTakeAndOnlyTheWholeModelHasItsName() =
        runTest {
            // As in a tunnel in which every attempt fails. This one waits for them in real time.
            answer = { if (starts.size == 1) send(content, end = 1_000_000) else refuse(503) }
            assertFailsWith<IOException> { fetch() }
            assertFalse(target.exists())
            starts.clear()
            answer = { send(content, it) }
            var first = 0f
            assertTrue(fetch { if (first == 0f) first = it })
            assertTrue(starts.single() > 0)
            assertTrue(first >= (starts.single() * 100L / content.size) / 100f)
            assertContentEquals(content, target.readBytes())
            assertEquals(listOf(target.name), files())
        }

    @Test
    fun aCancelledTakeEndsTheDownloadAndTheNextOneGoesOnWithIt() =
        runTest {
            leaveAPart()
            answer = { send(content, it) }
            assertTrue(fetch())
            assertTrue(starts.single() > 0)
            assertContentEquals(content, target.readBytes())
        }

    @Test
    fun aModelThatIsThereNeedsNoConnection() =
        runTest {
            assertTrue(fetch())
            starts.clear()
            server.stop(0)
            assertTrue(fetch())
            assertEquals(emptyList(), starts.toList())
        }

    @Test
    fun anotherFileOfTheSameSizeNeverGetsTheNameOfTheModel() =
        runTest {
            leaveAPart()
            val other = content.copyOf().also { it[2_000_000]++ }
            // Of the same version, so that only the digest can tell.
            answer = { send(other, it) }
            assertFalse(fetch())
            assertEquals(emptyList(), files())
        }

    @Test
    fun aModelReplacedOnTheHostIsNotSplicedOntoTheOldPart() =
        runTest {
            leaveAPart()
            val new = ByteArray(2_000_000) { 0x08 }
            answer = { send(new, tag = "\"2\"") }
            assertFalse(fetch())
            assertEquals(emptyList(), files())
        }

    @Test
    fun aHostThatRefusesTheRestLeavesTheDownloadToTheSdk() =
        runTest {
            leaveAPart()
            answer = { refuse(403) }
            assertFalse(fetch())
            // The SDK had to get it by itself.
            target.writeBytes(content)
            assertTrue(fetch())
            assertEquals(listOf(target.name), files())
        }

    @Test
    fun theLoginPageOfAHotelCostsNothingOfWhatIsHere() =
        runTest {
            leaveAPart()
            answer = { send("<html>Welcome</html>".encodeToByteArray()) }
            assertFalse(fetch())
            answer = { send(content, it) }
            assertTrue(fetch())
            assertTrue(starts.last() > 0)
            assertContentEquals(content, target.readBytes())
        }

    @Test
    fun anAppEndedBeforeTheLastStepDownloadsNothingAgain() =
        runTest {
            target.parentFile.mkdirs()
            File(target.path + ".arriving").writeBytes(content)
            assertTrue(fetch())
            assertEquals(emptyList(), starts.toList())
            assertContentEquals(content, target.readBytes())
        }

    @Test
    fun aHalfDownloadOfTheSdkAndADamagedModelAreReplaced() =
        runTest {
            target.parentFile.mkdirs()
            File(target.path + ".part").writeBytes(content.copyOf(1_000_000))
            target.writeBytes(content.copyOf(2_000_000))
            assertTrue(fetch())
            assertContentEquals(content, target.readBytes())
            assertEquals(listOf(target.name), files())
        }

    @Test
    fun aDeviceThatCannotKeepItSaysSoAndDoesNotStartTheSdk() =
        runTest {
            // Nothing can be written there, as on a full device.
            assertTrue(File(target.path + ".arriving/x").mkdirs())
            assertFailsWith<IOException> { fetch() }
            assertFalse(target.exists())
        }
}

private fun ByteArray.sha256() = toByteString().sha256().hex()
