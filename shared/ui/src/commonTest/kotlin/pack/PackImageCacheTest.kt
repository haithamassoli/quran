package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.mushaf.SurahHeaderFrame
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.pack.Ornament
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.testing.page10Line3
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class PackImageCacheTest {
    private val files = FakePackFiles()
    private val decoded = mutableListOf<String>()
    private var collections = 0

    private fun TestScope.cache(capacity: Int = 2) =
        PackImageCache(
            files = files,
            decodeMask = { bytes -> FakeImageBitmap(bytes.decodeToString()).also { decoded += it.name } },
            stackMasks = ::fakeStack,
            decodeImage = { bytes -> FakeImageBitmap(bytes.decodeToString()).also { decoded += it.name } },
            // Named for the colour the surah's ground is painted, which tells the themes apart, and for its size.
            remakeImage = { bytes, edit ->
                val pixels = edit(OrnamentPixels(IntArray(SIDE * SIDE) { GROUND }, SIDE))
                val ground = pixels.argb.first().takeIf { it != GROUND }
                val name =
                    listOfNotNull(
                        ground?.toHexString(),
                        bytes.decodeToString(),
                        "@2".takeIf {
                            pixels.width <
                                SIDE
                        },
                    )
                FakeImageBitmap(name.joinToString(" ")).also { decoded += it.name }
            },
            collectSoon = { collections++ },
            scope = supervisedScope(),
            pageCapacity = capacity,
        )

    @Test
    fun decodesTheFifteenLinesOfAPageAndSkipsEmptySlots() =
        runTest {
            files.emptyLines += 3 to 1
            val masks = cache().lineMasks(3)

            assertNull(masks.source(1))
            assertEquals("lines/3/2.png", masks.name(2))
            assertEquals("lines/3/15.png", masks.name(15))
            assertEquals(14, decoded.size)
        }

    @Test
    fun theTwoSizesOfAPageAreDecodedAndKeptApart() =
        runTest {
            val cache = cache()
            val full = cache.lineMasks(3)
            val half = cache.lineMasks(3, sample = 2)

            assertEquals("lines/3/1.png", full.name(1))
            assertEquals("lines/3/1.png@2", half.name(1))
            assertNotSame(full, half)
            assertSame(full, cache.decodedLineMasks(3))
            assertSame(half, cache.decodedLineMasks(3, sample = 2))
            assertSame(half, cache.lineMasks(3, sample = 2))
            assertEquals(30, decoded.size)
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
    fun facingPagesKeepTheirNeighboursUntilOnePageIsShownAgain() =
        runTest {
            val cache = cache(capacity = 2)
            cache.keepSpreads(true)
            val page1 = cache.lineMasks(1)
            for (page in 2..6) cache.lineMasks(page)
            assertSame(page1, cache.lineMasks(1))

            cache.keepSpreads(false)
            for (page in 7..8) cache.lineMasks(page)
            assertNotSame(page1, cache.lineMasks(1))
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
            assertNotNull(cache.lineMasks(5).source(1))
        }

    @Test
    fun decodedMasksAreHandedOutWithoutWaiting() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            files.gate = gate
            val cache = cache()
            assertNull(cache.decodedLineMasks(4))

            // Requested but still decoding: nothing to hand out yet.
            val pending = async { cache.lineMasks(4) }
            testScheduler.runCurrent()
            assertNull(cache.decodedLineMasks(4))

            gate.complete(Unit)
            assertSame(pending.await(), cache.decodedLineMasks(4))
        }

    @Test
    fun aFailedDecodeIsNotHandedOut() =
        runTest {
            files.failing = true
            val cache = cache()
            assertFailsWith<IllegalStateException> { cache.lineMasks(5) }
            assertNull(cache.decodedLineMasks(5))
        }

    @Test
    fun ornamentsComeInTheRequestedTheme() =
        runTest {
            val cache = cache()
            val night = cache.ornaments(Night)
            assertEquals("ornaments/verse_marker_night.png", (night.verseMarker as FakeImageBitmap).name)
            assertEquals(
                "ornaments/quarter_marker_left_night.png @2",
                (night.quarterMarkerLeft as FakeImageBitmap).name,
            )
            val day = cache.ornaments(Day)
            assertEquals("ornaments/chapter_header.png @2", (day.chapterHeader as FakeImageBitmap).name)
        }

    @Test
    fun thePaintedFramesAreMadeFromTheDayOnesInBothThemes() =
        runTest {
            val cache = cache()
            val grounds =
                mapOf(
                    OrnamentTheme(night = false, OrnamentStyle.GREEN) to "ff40a165",
                    OrnamentTheme(night = true, OrnamentStyle.GREEN) to "ff21543a",
                    OrnamentTheme(night = false, OrnamentStyle.BLUE) to "ff347fa0",
                    OrnamentTheme(night = true, OrnamentStyle.BLUE) to "ff16506c",
                    OrnamentTheme(night = false, OrnamentStyle.PURPLE) to "ff7c5da3",
                    OrnamentTheme(night = false, OrnamentStyle.PINK) to "ffcb7496",
                    OrnamentTheme(night = true, OrnamentStyle.RED) to "ff672324",
                )
            for ((theme, ground) in grounds) {
                val painted = cache.ornaments(theme)
                assertEquals("$ground ornaments/chapter_header.png @2", (painted.chapterHeader as FakeImageBitmap).name)
                assertEquals("$ground ornaments/verse_marker.png", (painted.verseMarker as FakeImageBitmap).name)
                assertEquals("$ground ornaments/page_marker.png @2", (painted.pageMarker as FakeImageBitmap).name)
                // Not a frame: it takes the bookmark's colour when it is drawn.
                assertEquals(
                    "ornaments/verse_marker_bookmark_symbol.png",
                    (painted.bookmarkSymbol as FakeImageBitmap).name,
                )
            }
        }

    @Test
    fun aPageIsReadyWithoutTheFramesItDoesNotDraw() =
        runTest {
            val header = CompletableDeferred<Unit>()
            files.ornamentGates[Ornament.CHAPTER_HEADER] = header
            val cache = cache()
            lateinit var coming: PageOrnaments
            val all = async { cache.ornaments(Day, onStart = { coming = it }) }
            testScheduler.runCurrent()

            assertTrue(coming.areReadyFor(page()))
            assertNotNull(coming.pageMarker)
            assertFalse(
                coming.areReadyFor(page(SurahHeaderFrame(surah = 2, line = 1, centerY = 0.5f))),
                "its surah's frame is still to come",
            )
            header.complete(Unit)
            assertSame(coming, all.await())
            assertTrue(coming.areReadyFor(page(SurahHeaderFrame(surah = 2, line = 1, centerY = 0.5f))))
        }

    /** At the start of the app, where the page it opens on has the decoders to itself. */
    @Test
    fun theOrnamentsOfTheFirstPageAreDecodedBeforeTheOthers() =
        runTest {
            files.pageGates[10] = CompletableDeferred()
            val cache = cache()
            val lines = async { cache.lineMasks(10) }
            lateinit var coming: PageOrnaments
            val all = async { cache.ornaments(Day, first = page(), onStart = { coming = it }) }
            testScheduler.runCurrent()

            assertTrue(coming.areReadyFor(page()))
            assertNull(coming.chapterHeader, "a surah's frame, which the page has not, waits for the lines")
            files.pageGates.getValue(10).complete(Unit)
            lines.await()
            assertNotNull(all.await().chapterHeader)
        }

    @Test
    fun theMarkerOfAnAyahComesWithItsBookmark() =
        runTest {
            val symbol = CompletableDeferred<Unit>()
            files.ornamentGates[Ornament.VERSE_MARKER_BOOKMARK_SYMBOL] = symbol
            lateinit var coming: PageOrnaments
            val all = async { cache().ornaments(Day, onStart = { coming = it }) }
            testScheduler.runCurrent()

            assertNull(coming.verseMarker, "a bookmarked ayah would show its number until the symbol comes")
            symbol.complete(Unit)
            assertNotNull(all.await().verseMarker)
        }

    @Test
    fun aBookmarkedMarkerUsesTheOutlineByDayAndThePlainFrameByNight() =
        runTest {
            val cache = cache()
            val day = cache.ornaments(Day)
            assertEquals("ornaments/verse_marker_outline.png", (day.badgeFrame as FakeImageBitmap).name)
            assertEquals("ornaments/verse_marker_bookmark_symbol.png", (day.bookmarkSymbol as FakeImageBitmap).name)

            decoded.clear()
            val night = cache.ornaments(Night)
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
            val night = cache.ornaments(Night)
            assertSame(night, cache.ornaments(Night))

            cache.ornaments(Day)
            decoded.clear()
            val again = cache.ornaments(Night)

            assertNotSame(night, again)
            assertTrue(decoded.isNotEmpty(), "the night set is decoded again")
        }

    @Test
    fun aPrefetchWaitsForThePageOnScreen() =
        runTest {
            val onScreen = CompletableDeferred<Unit>()
            files.pageGates[10] = onScreen
            val cache = cache(capacity = 5)
            val current = async { cache.lineMasks(10) }
            val neighbour = async { cache.lineMasks(11, prefetch = true) }
            testScheduler.runCurrent()

            assertTrue(decoded.none { it.startsWith("lines/11/") }, "the neighbour waits")
            onScreen.complete(Unit)
            current.await()
            neighbour.await()
            assertTrue(decoded.take(15).all { it.startsWith("lines/10/") }, "the page on screen decodes first")
            assertEquals(30, decoded.size)
        }

    @Test
    fun aPrefetchWaitsForTheOrnaments() =
        runTest {
            val ornaments = CompletableDeferred<Unit>()
            files.ornamentGate = ornaments
            val cache = cache()
            val theme = async { cache.ornaments(Day) }
            val neighbour = async { cache.lineMasks(11, prefetch = true) }
            testScheduler.runCurrent()

            assertTrue(decoded.isEmpty(), "every page draws the ornaments, so they go first")
            ornaments.complete(Unit)
            theme.await()
            neighbour.await()
            assertTrue(decoded.last().startsWith("lines/11/"))
        }

    @Test
    fun anUrgentRequestPromotesAWaitingPrefetch() =
        runTest {
            files.pageGates[10] = CompletableDeferred()
            val cache = cache(capacity = 5)
            val current = async { cache.lineMasks(10) }
            val neighbour = async { cache.lineMasks(11, prefetch = true) }
            testScheduler.runCurrent()

            // A jump made page 11 the page on screen while page 10 is still decoding.
            val promoted = cache.lineMasks(11)

            assertSame(promoted, neighbour.await(), "the promoted request shares the prefetch's decode")
            assertEquals(15, decoded.size)
            current.cancel()
        }

    @Test
    fun aPageComingOnScreenStopsWaiting() =
        runTest {
            files.pageGates[10] = CompletableDeferred()
            val cache = cache(capacity = 5)
            val currentPage = mutableIntStateOf(10)
            val current = async { cache.lineMasksInTurn(10) { currentPage.intValue == 10 } }
            val neighbour = async { cache.lineMasksInTurn(11) { currentPage.intValue == 11 } }
            testScheduler.runCurrent()
            assertTrue(decoded.isEmpty())

            currentPage.intValue = 11
            Snapshot.sendApplyNotifications()

            assertEquals("lines/11/1.png", neighbour.await().name(1))
            current.cancel()
        }

    @Test
    fun aFailedUrgentLoadReleasesThePrefetches() =
        runTest {
            files.failingPages += 10
            val cache = cache(capacity = 5)
            val current = async { runCatching { cache.lineMasks(10) } }
            val neighbour = async { cache.lineMasks(11, prefetch = true) }

            assertNotNull(neighbour.await().source(1))
            assertTrue(current.await().isFailure)
            assertEquals(15, decoded.size)
        }

    @Test
    fun trimKeepsTheMostRecentPagesAndReloadsTheOthers() =
        runTest {
            val cache = cache(capacity = 5)
            val first = cache.lineMasks(1)
            val second = cache.lineMasks(2)
            val third = cache.lineMasks(3)
            val ornaments = cache.ornaments(Day)

            cache.trim(keep = 2).join()
            decoded.clear()

            assertSame(second, cache.lineMasks(2))
            assertSame(third, cache.lineMasks(3))
            assertSame(ornaments, cache.ornaments(Day), "every page draws the ornaments")
            assertEquals(0, decoded.size)
            assertNotSame(first, cache.lineMasks(1), "a trimmed page is decoded again")
            assertEquals(15, decoded.size)
        }

    @Test
    fun turningPagesAsksForACollectionOnceInAFewPagesOnlyWhenPagesWereDropped() =
        runTest {
            val cache = cache(capacity = 3)
            // Pages 1 to 3 fit, so nothing was let go of. From page 4 on each load drops one: 6, 9 and 12 ask.
            val after =
                (1..12).map { page ->
                    cache.lineMasks(page)
                    collections
                }

            assertEquals(listOf(0, 0, 0, 0, 0, 1, 1, 1, 2, 2, 2, 3), after)

            repeat(10) { cache.lineMasks(12) }
            assertEquals(3, collections, "a page that is still kept drops nothing")
        }

    @Test
    fun trimAsksForACollection() =
        runTest {
            val cache = cache()
            cache.lineMasks(1)

            cache.trim(keep = 0).join()

            assertEquals(1, collections)
        }

    @Test
    fun aLoadTrimmedWhileDecodingStillReachesItsCaller() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            files.pageGates[7] = gate
            val cache = cache(capacity = 5)
            val waiting = async { cache.lineMasks(7) }
            testScheduler.runCurrent()

            cache.trim(keep = 0).join()
            gate.complete(Unit)

            assertEquals("lines/7/1.png", waiting.await().name(1))
            // The next request is not handed a cancelled or stale load: it decodes the page again.
            decoded.clear()
            cache.lineMasks(7)
            assertEquals(15, decoded.size)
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
    val pageGates = mutableMapOf<Int, CompletableDeferred<Unit>>()
    var ornamentGate: CompletableDeferred<Unit>? = null
    val ornamentGates = mutableMapOf<Ornament, CompletableDeferred<Unit>>()
    var failing = false
    val failingPages = mutableSetOf<Int>()

    override suspend fun lineImage(
        page: Int,
        line: Int,
    ): ByteArray? {
        gate?.await()
        pageGates[page]?.await()
        check(!failing && page !in failingPages) { "Disk error" }
        return if (page to line in emptyLines) null else "lines/$page/$line.png".encodeToByteArray()
    }

    // Like the real pack: the badge frame and symbol have no night file, so their day file is served.
    override suspend fun ornament(
        name: Ornament,
        night: Boolean,
    ): ByteArray {
        ornamentGate?.await()
        ornamentGates[name]?.await()
        val nightVariant = night && name !in setOf(Ornament.VERSE_MARKER_OUTLINE, Ornament.VERSE_MARKER_BOOKMARK_SYMBOL)
        return "ornaments/${name.fileName}${if (nightVariant) "_night" else ""}.png".encodeToByteArray()
    }

    override suspend fun font(font: PackFont): ByteArray? = null
}

/** A supervisor, like the app's scope: one failed decode must not cancel the others. */
internal fun TestScope.supervisedScope() =
    CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job))

/** Keeps each line's name in the atlas's, one per line ("" for an empty slot), and the sample after the last. */
internal fun fakeStack(
    page: Int,
    lines: List<ImageBitmap?>,
    sample: Int,
): PageLineMasks {
    val suffix = if (sample == 1) "" else "@$sample"
    val names = lines.map { line -> (line as FakeImageBitmap?)?.name?.let { it + suffix } ?: "" }
    val sources = lines.mapIndexed { index, line -> line?.let { IntRect(0, index, 1, index + 1) } }
    return PageLineMasks(page, FakeImageBitmap(names.joinToString("|")), sources)
}

private fun PageLineMasks.name(line: Int): String = (atlas as FakeImageBitmap).name.split("|")[line - 1]

/** A bitmap that only knows the file it was decoded from; real bitmaps need the platform's graphics. */
internal class FakeImageBitmap(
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

private fun page(vararg headers: SurahHeaderFrame) = page10Line3().copy(surahHeaders = headers.toList())

/** The green of the surah's ground in the pack's own frame, half seen through, and the side of the test's frames. */
private const val GROUND = 0x4A8A561F
private const val SIDE = 2

private val Day = OrnamentTheme(night = false, OrnamentStyle.CLASSIC)
private val Night = OrnamentTheme(night = true, OrnamentStyle.CLASSIC)
