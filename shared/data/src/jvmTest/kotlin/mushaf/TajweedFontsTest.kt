package com.haithamassoli.aywabayan.data.mushaf

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.toByteString
import okio.IOException
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TajweedFontsTest {
    @Test
    fun verifiesBothCachedAndDownloadedPagesBeforeRendering() =
        runTest {
            val cache = createTempDirectory().toFile()
            try {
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
            } finally {
                cache.deleteRecursively()
            }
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

    private fun inFolder(test: suspend TestScope.(File) -> Unit) =
        runTest {
            val root = createTempDirectory().toFile()
            try {
                test(root)
            } finally {
                root.deleteRecursively()
            }
        }

    private fun fonts(
        root: File,
        fetch: suspend (Int) -> ByteArray,
    ) = TajweedFonts(root.resolve("cache").path, downloads = { root.kept.path }, fetch)

    private val File.kept get() = resolve("kept")

    private val digests = (1..Mushaf.PAGE_COUNT).map(::digest)

    private fun digest(page: Int) = font(page).toByteString().sha256().hex()

    private fun font(page: Int) = "font of page $page".encodeToByteArray()
}
