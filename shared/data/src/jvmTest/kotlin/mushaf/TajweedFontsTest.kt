package com.haithamassoli.aywabayan.data.mushaf

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.inFolder
import com.haithamassoli.aywabayan.data.network.UnansweredException
import com.haithamassoli.aywabayan.data.network.streamingClient
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.toByteString
import okio.IOException
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class TajweedFontsTest {
    @Test
    fun verifiesBothCachedAndDownloadedPagesBeforeRendering() =
        inFolder { cache ->
            val original = byteArrayOf(1, 2, 3)
            val digest = original.toByteString().sha256().hex()
            var calls = 0
            val fonts =
                TajweedFonts(cache.path, downloads = { cache.resolve("kept").path }) { page ->
                    assertEquals(3, page)
                    calls++
                    original.copyOf()
                }
            fonts.page(3, digest).fill(0)
            assertContentEquals(original, fonts.page(3, digest))
            assertEquals(1, calls)
            cache.resolve("qcf4/3.ttf").writeBytes(byteArrayOf(3, 2, 1))
            assertContentEquals(original, fonts.page(3, digest))
            assertEquals(2, calls)
            assertFailsWith<IllegalStateException> { fonts.page(3, "wrong digest") }
            assertFailsWith<IllegalArgumentException> { fonts.page(605, digest) }
        }

    @Test
    fun aDownloadGoesOnFromWhatItHasAndOutlivesTheCache() =
        inFolder { root ->
            val fetched = mutableListOf<Int>()
            var online = 10
            val fonts =
                fonts(root) { page ->
                    if (fetched.size == online) throw IOException("offline")
                    fetched += page
                    font(page)
                }
            fonts.page(2, digests[1])

            // The connection drops: what came stays, and the page opened before was not fetched twice.
            assertFailsWith<IOException> { fonts.download(digests) {} }
            assertEquals((listOf(2, 1) + (3..10)), fetched)
            assertEquals(10, fonts.saved(digests).pages)

            online = Int.MAX_VALUE
            var last = SavedFonts()
            fonts.download(digests) { last = it }
            assertEquals(Mushaf.PAGE_COUNT, fetched.size)
            assertEquals(SavedFonts(Mushaf.PAGE_COUNT, root.kept.listFiles()!!.sumOf { it.length() }), last)

            // The system empties the cache, and there is no connection: every page still opens.
            root.resolve("cache").deleteRecursively()
            online = fetched.size
            assertContentEquals(font(300), fonts.page(300, digests[299]))

            fonts.removeDownload()
            assertEquals(SavedFonts(), fonts.saved(digests))
        }

    @Test
    fun aPageWhoseFontChangedStopsNoOtherAndComesWithTheNextDownload() =
        inFolder { root ->
            var last = SavedFonts()
            val changed = fonts(root) { page -> font(if (page == 5) 605 else page) }
            changed.download(digests) { last = it }
            assertEquals(Mushaf.PAGE_COUNT - 1 to 1, last.pages to last.changed)
            assertEquals(last, changed.saved(digests), "the page left out was forgotten after a restart")

            // The server has the right font after all, as when a stale copy answered the first time.
            fonts(root) { font(it) }.download(digests) { last = it }
            assertEquals(Mushaf.PAGE_COUNT to 0, last.pages to last.changed)
            assertEquals(Mushaf.PAGE_COUNT, root.kept.listFiles()!!.size, "the mark of the page stayed")
        }

    @Test
    fun anUpdateOfTheAppReplacesTheFontsItCorrects() =
        inFolder { root ->
            fonts(root) { font(it) }.download(digests) {}
            val corrected = digests.toMutableList().also { it[4] = digest(605) }
            val updated = fonts(root) { font(605) }
            assertEquals(Mushaf.PAGE_COUNT - 1, updated.saved(corrected).pages)

            updated.download(corrected) {}
            assertEquals(Mushaf.PAGE_COUNT, root.kept.listFiles()!!.size, "the old font stayed")
            assertContentEquals(font(605), updated.page(5, corrected[4]))
        }

    @Test
    fun aDamagedDownloadIsMendedWhereItIs() =
        inFolder { root ->
            val fonts = fonts(root) { font(it) }
            fonts.download(digests) {}
            val file = root.kept.listFiles()!!.first { it.name.startsWith("7-") }
            file.writeBytes(byteArrayOf(1))
            assertContentEquals(font(7), fonts.page(7, digests[6]))
            assertContentEquals(font(7), file.readBytes(), "the page went to the cache, which the system may empty")

            file.writeBytes(ByteArray(0))
            assertEquals(Mushaf.PAGE_COUNT - 1, fonts.saved(digests).pages, "an empty file counted as a page")
        }

    @Test
    fun aPageOpensWhileTheDownloadWaitsForTheNetwork() =
        inFolder { root ->
            val asked = CompletableDeferred<Unit>()
            val fonts =
                fonts(root) { page ->
                    if (page == 1) {
                        asked.complete(Unit)
                        awaitCancellation()
                    }
                    font(page)
                }
            val download = launch { fonts.download(digests) {} }
            asked.await()
            assertContentEquals(font(9), fonts.page(9, digests[8]))
            download.cancelAndJoin()
        }

    @Test
    fun aDownloadAsksForNothingWhileAPageIsBeingOpened() =
        inFolder { root ->
            val asked = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            val requests = AtomicInteger()
            val fonts =
                fonts(root) { page ->
                    requests.incrementAndGet()
                    if (page == 604) {
                        asked.complete(Unit)
                        gate.await()
                    }
                    font(page)
                }
            val opened = launch { fonts.page(604, digests[603]) }
            asked.await()
            val download = launch { fonts.download(digests) {} }
            // The files are read on threads of their own, in real time.
            withContext(Dispatchers.IO) { delay(200) }
            assertEquals(1, requests.get())
            gate.complete(Unit)
            opened.join()
            download.join()
            assertEquals(Mushaf.PAGE_COUNT, fonts.saved(digests).pages)
        }

    @Test
    fun onlyAPageThatIsNotOnTheDeviceWaitsForItsTurnAndADownloadWaitsForIt() =
        inFolder { root ->
            val requests = AtomicInteger()
            val fonts =
                fonts(root) { page ->
                    requests.incrementAndGet()
                    font(page)
                }
            val turn = CompletableDeferred<Unit>()
            val waits = CompletableDeferred<Unit>()
            val opened =
                launch {
                    fonts.page(9, digests[8]) {
                        waits.complete(Unit)
                        turn.await()
                    }
                }
            waits.await()
            val download = launch { fonts.download(digests) {} }
            // The files are read on threads of their own, in real time.
            withContext(Dispatchers.IO) { delay(200) }
            assertEquals(0, requests.get(), "the download went before a page that waits")
            turn.complete(Unit)
            opened.join()
            download.join()
            assertContentEquals(font(9), fonts.page(9, digests[8]) { error("a page on the device waited") })
        }

    @Test
    fun theCountOfPagesOnlyGrowsWhateverOrderTheyArriveIn() =
        inFolder { root ->
            val steps = mutableListOf<SavedFonts>()
            // Every third page takes longest.
            val fonts =
                fonts(root) { page ->
                    delay(1L + page % 3)
                    font(page)
                }
            fonts.page(7, digests[6])
            fonts.download(digests) { steps += it }
            assertEquals((0..Mushaf.PAGE_COUNT).toList(), steps.map { it.pages })
            assertEquals(steps.sortedBy { it.bytes }, steps)
            assertEquals(steps.last(), fonts.saved(digests))
        }

    @Test
    fun aCutConnectionEndsNoDownloadAndLosesNoPage() =
        inFolder { root ->
            val asked = AtomicInteger()
            val fonts =
                fonts(root) { page ->
                    if (asked.incrementAndGet() == 20) throw UnansweredException("cut")
                    font(page)
                }
            fonts.download(digests) {}
            assertEquals(Mushaf.PAGE_COUNT, fonts.saved(digests).pages)
            assertEquals(Mushaf.PAGE_COUNT + 1, asked.get())
        }

    @Test
    fun aFullDiskEndsTheDownloadWithoutAskingForMore() =
        inFolder { root ->
            val asked = AtomicInteger()
            val fonts =
                fonts(root) { page ->
                    // From now on nothing can be written there.
                    if (asked.incrementAndGet() == 10) root.kept.apply { deleteRecursively() }.writeText("")
                    font(page)
                }
            assertFailsWith<IOException> { fonts.download(digests) {} }
            assertTrue(asked.get() <= 13, "$asked requests")
        }

    @Test
    fun onlyAnAnswerThatMayChangeIsAskedForAgain() =
        inFolder { _ ->
            var status = 200
            val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
            server.createContext("/") { exchange ->
                exchange.responseHeaders.add("Retry-After", "7")
                // A body cut short.
                exchange.sendResponseHeaders(if (status == 0) 200 else status, if (status == 0) 100 else 3)
                exchange.responseBody.write(byteArrayOf(1, 2, 3))
                runCatching { exchange.close() }
            }
            server.start()
            val host = "http://localhost:${server.address.port}"
            streamingClient(stallMillis = 5_000, retries = 0).use { http ->
                suspend fun unanswered() = assertFailsWith<UnansweredException> { fetchFont(5, http, host) }
                assertContentEquals(byteArrayOf(1, 2, 3), fetchFont(5, http, host))
                for (code in listOf(429, 503)) {
                    status = code
                    val failure = unanswered()
                    assertEquals(7.seconds to true, failure.wait to failure.isRefusal)
                }
                status = 404
                assertFailsWith<IllegalStateException> { fetchFont(5, http, host) }
                status = 0
                assertFalse(unanswered().isRefusal)
                server.stop(0)
                assertFalse(unanswered().isRefusal)
            }
        }

    private fun fonts(
        root: File,
        fetch: suspend (Int) -> ByteArray,
    ) = TajweedFonts(root.resolve("cache").path, downloads = { root.kept.path }, fetch = fetch)

    private val File.kept get() = resolve("kept")

    private val digests = (1..Mushaf.PAGE_COUNT).map(::digest)

    private fun digest(page: Int) = font(page).toByteString().sha256().hex()

    private fun font(page: Int) = "font of page $page".encodeToByteArray()
}
