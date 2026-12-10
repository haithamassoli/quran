package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.util.LruMap
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.pack.Ornament
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The 15 decoded line masks of one page. */
@Immutable
internal class PageLineMasks(
    val page: Int,
    private val masks: List<ImageBitmap?>,
) {
    init {
        require(masks.size == Mushaf.LINES_PER_PAGE) { "A page has ${Mushaf.LINES_PER_PAGE} lines: ${masks.size}" }
    }

    /** The alpha mask of 1-based [line], or `null` for an empty slot. */
    operator fun get(line: Int): ImageBitmap? = masks[line - 1]
}

/** The ornament bitmaps of one theme (day or night), decoded together because every page needs most of them. */
@Immutable
internal class PageOrnaments(
    val verseMarker: ImageBitmap?,
    val chapterHeader: ImageBitmap?,
    val pageMarker: ImageBitmap?,
    val quarterMarkerLeft: ImageBitmap?,
    val quarterMarkerRight: ImageBitmap?,
    /**
     * The marker frame of a bookmarked ayah: `verse_marker_outline` by day; by night the night [verseMarker], as
     * the Ayah app has no night outline (spec 01 §3.3).
     */
    val badgeFrame: ImageBitmap?,
    /**
     * The bookmark drawn over [badgeFrame] instead of the ayah number, tinted with the bookmark colour at draw
     * time (day file in both themes).
     */
    val bookmarkSymbol: ImageBitmap?,
)

/**
 * Turns the bytes of [DataPackFiles] into bitmaps for the mushaf pages.
 *
 * Decoding a page (15 PNGs of 1440×232) takes tens of milliseconds, so it runs on [scope] (a background
 * dispatcher), never on the main thread, and every result is shared: concurrent requests for the same page
 * await the same decode, and the [pageCapacity] most recent pages stay in memory. Five pages cover the page
 * on screen, its two pre-composed neighbours and two pages the reader swiped back from, at about 5 MB a page
 * of 8-bit alpha masks on both platforms ([decodeLineMask]).
 *
 * Only the ornaments of the theme asked for last are kept: after a theme switch the other set (about 12 MB of
 * bitmaps) is not needed until the next switch.
 *
 * A request that is cancelled (the page scrolled out of composition) does not cancel the decode, which runs in
 * [scope]: the reader usually comes back to that page. A failed decode is not cached and is retried next time.
 */
internal class PackImageCache(
    private val files: DataPackFiles,
    private val decodeMask: (ByteArray) -> ImageBitmap = ::decodeLineMask,
    private val decodeImage: (ByteArray) -> ImageBitmap = ::decodeOrnament,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    pageCapacity: Int = PAGE_CAPACITY,
) {
    private val lock = Mutex()
    private val pages = LruMap<Int, Deferred<PageLineMasks>>(pageCapacity)
    private val ornaments = LruMap<Boolean, Deferred<PageOrnaments>>(capacity = 1)

    /** The line masks of [page] (`1..604`). */
    suspend fun lineMasks(page: Int): PageLineMasks {
        require(Mushaf.isValidPage(page)) { "No such page: $page" }
        val load = lock.withLock { pages.getOrPut(page) { scope.async { decodePage(page) } } }
        return awaitOrForget(load) { pages.remove(page, load) }
    }

    /** The ornaments of the light theme, or of the dark theme when [night]. */
    suspend fun ornaments(night: Boolean): PageOrnaments {
        val load = lock.withLock { ornaments.getOrPut(night) { scope.async { decodeOrnaments(night) } } }
        return awaitOrForget(load) { ornaments.remove(night, load) }
    }

    private suspend fun <T> awaitOrForget(
        load: Deferred<T>,
        forget: () -> Unit,
    ): T =
        try {
            load.await()
        } catch (e: CancellationException) {
            // The caller went away; the shared load carries on for the next caller.
            throw e
        } catch (e: Exception) {
            lock.withLock(action = forget)
            throw e
        }

    private suspend fun decodePage(page: Int): PageLineMasks =
        coroutineScope {
            val masks =
                (1..Mushaf.LINES_PER_PAGE)
                    .map { line ->
                        async {
                            // One "decodePage" section per line image: the lines decode in parallel, on several
                            // threads, and a section cannot span the suspension that waits for them.
                            files.lineImage(page, line)?.let { bytes ->
                                traceSection("decodePage") { decodeMask(bytes) }
                            }
                        }
                    }.awaitAll()
            PageLineMasks(page, masks)
        }

    private suspend fun decodeOrnaments(night: Boolean): PageOrnaments =
        coroutineScope {
            // The night theme draws a bookmarked ayah on the plain night frame, so the outline is not needed.
            val needed = if (night) Ornament.entries - Ornament.VERSE_MARKER_OUTLINE else Ornament.entries
            val decoded =
                needed.associateWith { name ->
                    async { files.ornament(name, night)?.let(decodeImage) }
                }

            suspend fun get(name: Ornament): ImageBitmap? = decoded.getValue(name).await()

            val verseMarker = get(Ornament.VERSE_MARKER)
            PageOrnaments(
                verseMarker = verseMarker,
                chapterHeader = get(Ornament.CHAPTER_HEADER),
                pageMarker = get(Ornament.PAGE_MARKER),
                quarterMarkerLeft = get(Ornament.QUARTER_MARKER_LEFT),
                quarterMarkerRight = get(Ornament.QUARTER_MARKER_RIGHT),
                badgeFrame = if (night) verseMarker else get(Ornament.VERSE_MARKER_OUTLINE),
                bookmarkSymbol = get(Ornament.VERSE_MARKER_BOOKMARK_SYMBOL),
            )
        }

    private companion object {
        const val PAGE_CAPACITY = 5
    }
}
