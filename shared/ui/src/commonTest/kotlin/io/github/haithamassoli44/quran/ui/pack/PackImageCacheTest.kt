package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import io.github.haithamassoli44.quran.data.pack.DataPackFiles
import io.github.haithamassoli44.quran.data.pack.Ornament
import io.github.haithamassoli44.quran.data.pack.PackFont
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class PackImageCacheTest {
    private val files = FakePackFiles()
    private val decoded = mutableListOf<String>()

    private fun TestScope.cache(capacity: Int = 2) =
        PackImageCache(
            files = files,
            decodeMask = { bytes -> FakeImageBitmap(bytes.decodeToString()).also { decoded += it.name } },
            decodeImage = { bytes -> FakeImageBitmap(bytes.decodeToString()).also { decoded += it.name } },
            // A supervisor, like the app's scope: one failed decode must not cancel the others.
            scope =
                CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job)),
            pageCapacity = capacity,
        )

    @Test
    fun decodesTheFifteenLinesOfAPageAndSkipsEmptySlots() =
        runTest {
            files.emptyLines += 3 to 1
            val masks = cache().lineMasks(3)

            assertNull(masks[1])
            assertEquals("lines/3/2.png", (masks[2] as FakeImageBitmap).name)
            assertEquals("lines/3/15.png", (masks[15] as FakeImageBitmap).name)
            assertEquals(14, decoded.size)
        }

    @Test
    fun concurrentRequestsShareOneDecode() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            files.gate = gate
            val cache = cache()
            val first = async { cache.lineMasks(10) }
            val second = async { cache.lineMasks(10) }
            gate.complete(Unit)

            assertSame(first.await(), second.await())
            assertEquals(15, decoded.size)
        }

    @Test
    fun keepsOnlyTheMostRecentPages() =
        runTest {
            val cache = cache(capacity = 2)
            val page1 = cache.lineMasks(1)
            cache.lineMasks(2)
            assertSame(page1, cache.lineMasks(1))
            cache.lineMasks(3)

            // Page 2 was the least recently used and is decoded again.
            decoded.clear()
            cache.lineMasks(2)
            assertEquals(15, decoded.size)
            decoded.clear()
            cache.lineMasks(3)
            assertEquals(0, decoded.size)
        }

    @Test
    fun aFailedDecodeIsRetried() =
        runTest {
            files.failing = true
            val cache = cache()
            assertFailsWith<IllegalStateException> { cache.lineMasks(5) }

            files.failing = false
            assertNotNull(cache.lineMasks(5)[1])
        }

    @Test
    fun ornamentsComeInTheRequestedTheme() =
        runTest {
            val cache = cache()
            val night = cache.ornaments(night = true)
            assertEquals("ornaments/verse_marker_night.png", (night.verseMarker as FakeImageBitmap).name)
            assertEquals("ornaments/quarter_marker_left_night.png", (night.quarterMarkerLeft as FakeImageBitmap).name)
            val day = cache.ornaments(night = false)
            assertEquals("ornaments/chapter_header.png", (day.chapterHeader as FakeImageBitmap).name)
        }

    @Test
    fun aBookmarkedMarkerUsesTheOutlineByDayAndThePlainFrameByNight() =
        runTest {
            val cache = cache()
            val day = cache.ornaments(night = false)
            assertEquals("ornaments/verse_marker_outline.png", (day.badgeFrame as FakeImageBitmap).name)
            assertEquals("ornaments/verse_marker_bookmark_symbol.png", (day.bookmarkSymbol as FakeImageBitmap).name)

            decoded.clear()
            val night = cache.ornaments(night = true)
            assertSame(night.verseMarker, night.badgeFrame)
            assertEquals("ornaments/verse_marker_night.png", (night.badgeFrame as FakeImageBitmap).name)
            // The bookmark symbol has no night file; the day one is tinted in both themes.
            assertEquals("ornaments/verse_marker_bookmark_symbol.png", (night.bookmarkSymbol as FakeImageBitmap).name)
            assertTrue("ornaments/verse_marker_outline.png" !in decoded, "the outline is not decoded by night")
        }

    @Test
    fun onlyTheLastRequestedThemeStaysDecoded() =
        runTest {
            val cache = cache()
            val night = cache.ornaments(night = true)
            assertSame(night, cache.ornaments(night = true))

            cache.ornaments(night = false)
            decoded.clear()
            val again = cache.ornaments(night = true)

            assertNotSame(night, again)
            assertTrue(decoded.isNotEmpty(), "the night set is decoded again")
        }

    @Test
    fun rejectsPagesOutsideTheMushaf() =
        runTest {
            assertFailsWith<IllegalArgumentException> { cache().lineMasks(605) }
        }
}

/** Serves each file's path as its content, so a decoded fake bitmap tells which file it came from. */
private class FakePackFiles : DataPackFiles {
    val emptyLines = mutableSetOf<Pair<Int, Int>>()
    var gate: CompletableDeferred<Unit>? = null
    var failing = false

    override suspend fun lineImage(
        page: Int,
        line: Int,
    ): ByteArray? {
        gate?.await()
        check(!failing) { "Disk error" }
        return if (page to line in emptyLines) null else "lines/$page/$line.png".encodeToByteArray()
    }

    // Like the real pack: the badge frame and symbol have no night file, so their day file is served.
    override suspend fun ornament(
        name: Ornament,
        night: Boolean,
    ): ByteArray {
        val nightVariant = night && name !in setOf(Ornament.VERSE_MARKER_OUTLINE, Ornament.VERSE_MARKER_BOOKMARK_SYMBOL)
        return "ornaments/${name.fileName}${if (nightVariant) "_night" else ""}.png".encodeToByteArray()
    }

    override suspend fun font(font: PackFont): ByteArray? = null
}

private class FakeImageBitmap(
    val name: String,
) : ImageBitmap {
    override val width: Int = 1
    override val height: Int = 1
    override val config: ImageBitmapConfig = ImageBitmapConfig.Alpha8
    override val colorSpace: ColorSpace = ColorSpaces.Srgb
    override val hasAlpha: Boolean = true

    override fun readPixels(
        buffer: IntArray,
        startX: Int,
        startY: Int,
        width: Int,
        height: Int,
        bufferOffset: Int,
        stride: Int,
    ) = Unit

    override fun prepareToDraw() = Unit
}
