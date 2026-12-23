package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The ornament bitmaps of one [OrnamentTheme], decoded together because every page needs most of them. */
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
 * Only the ornaments of the theme asked for last are kept: after a theme switch the other set (about 7 MB of
 * bitmaps) is not needed until the next switch.
 *
 * A request that is cancelled (the page scrolled out of composition) does not cancel the decode, which runs in
 * [scope]: the reader usually comes back to that page. A failed decode is not cached and is retried next time.
 *
 * A page's lines are stacked into one bitmap ([PageLineMasks]), one texture for the render thread to create. Two
 * pages side by side on a phone draw each line at about half its width, so they ask for half-size masks
 * ([lineMasks]' `sample`), a quarter of the memory. The two sizes of a page are cached apart.
 *
 * The page the reader waits for decodes first. After a jump or at a cold start the pager asks for the page on
 * screen and both neighbours at once, 45 line decodes on a pool with one thread per core. A neighbour is asked
 * for as a prefetch ([lineMasksInTurn]): each of its lines waits until no urgent load (a page on screen, the
 * ornaments) is left, and moves up as soon as the page itself comes on screen. The page on screen is never
 * throttled: it keeps the whole pool, as a bounded pool would make every jump slower.
 */
internal class PackImageCache(
    private val files: DataPackFiles,
    private val decodeMask: (ByteArray) -> ImageBitmap = ::decodeLineMask,
    private val stackMasks: (page: Int, lines: List<ImageBitmap?>, sample: Int) -> PageLineMasks = ::stackLineMasks,
    private val decodeImage: (ByteArray) -> ImageBitmap = ::decodeOrnament,
    private val remakeImage: (ByteArray, (OrnamentPixels) -> OrnamentPixels) -> ImageBitmap = ::remakeOrnament,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    pageCapacity: Int = PAGE_CAPACITY,
) {
    private val lock = Mutex()
    private val pages = LruMap<MaskKey, PageLoad>(maxOf(pageCapacity, SPREAD_CAPACITY))
    private val singlePages = pageCapacity
    private val kept = MutableStateFlow(pageCapacity)
    private val ornaments = LruMap<OrnamentTheme, Deferred<PageOrnaments>>(capacity = 1)

    /** Urgent loads still running; prefetched lines start only while there are none. */
    private val urgentLoads = MutableStateFlow(0)

    /**
     * Two facing pages are on screen: they and the two pairs composed beside them are six pages, so five would
     * decode some again at every turn. Only windows that show two pages pay for the room.
     */
    fun keepSpreads(on: Boolean) {
        kept.value = if (on) SPREAD_CAPACITY else singlePages
    }

    /**
     * The line masks of [page] (`1..604`), [sample] times smaller than the line images on each side (1 or 2, as
     * [stackLineMasks]). A [prefetch] decodes after the urgent loads; a later request without it makes the shared
     * decode urgent.
     */
    suspend fun lineMasks(
        page: Int,
        prefetch: Boolean = false,
        sample: Int = 1,
    ): PageLineMasks {
        require(Mushaf.isValidPage(page)) { "No such page: $page" }
        val key = MaskKey(page, sample)
        val load =
            lock.withLock {
                pages[key]?.also { if (!prefetch) it.makeUrgent() }
                    ?: PageLoad(key, prefetch).also {
                        pages[key] = it
                        pages.trimToSize(kept.value)
                    }
            }
        return awaitOrForget(load.masks) { pages.remove(key, load) }
    }

    /**
     * The line masks of [page] for a pager: urgent while [isCurrent], else a prefetch until [isCurrent] turns
     * true. [isCurrent] reads snapshot state (the pager's current page), so the switch needs no recomposition.
     */
    suspend fun lineMasksInTurn(
        page: Int,
        sample: Int = 1,
        isCurrent: () -> Boolean,
    ): PageLineMasks {
        if (isCurrent()) return lineMasks(page, sample = sample)
        return coroutineScope {
            val prefetched = async { lineMasks(page, prefetch = true, sample = sample) }
            val promoted =
                async {
                    snapshotFlow(isCurrent).first { it }
                    lineMasks(page, sample = sample)
                }
            // Usually the same decode; they differ only when the prefetch was evicted before the page came on
            // screen, and then the urgent one must not wait behind the stale prefetch.
            select {
                prefetched.onAwait { it }
                promoted.onAwait { it }
            }.also { coroutineContext.cancelChildren() }
        }
    }

    /**
     * The line masks of [page] if they are decoded and still kept, without waiting; `null` otherwise, and also when
     * another caller holds the cache at that moment. A page that comes back into composition (the mushaf after the
     * tafsir mode, the reader after another screen) starts from them and draws its lines in its first frame; it
     * still asks [lineMasks] for the rest.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun decodedLineMasks(
        page: Int,
        sample: Int = 1,
    ): PageLineMasks? {
        // The map is changed under the lock from background threads; this runs in composition and must not wait.
        if (!lock.tryLock()) return null
        return try {
            // The experimental getters, read only once the load completed: one that failed or was cancelled has an
            // exception, and getCompleted would throw it.
            pages[MaskKey(page, sample)]
                ?.masks
                ?.takeIf {
                    it.isCompleted && it.getCompletionExceptionOrNull() == null
                }?.getCompleted()
        } finally {
            lock.unlock()
        }
    }

    /**
     * Lets go of every page but the [keep] most recently asked for, when the system wants memory back (low memory,
     * or the app went to the background). Those cover the page on screen and its neighbours; a page dropped while
     * it is still on screen keeps its masks in composition, so dropping it would free nothing.
     *
     * Entries only leave the map: nothing is cancelled, so a caller awaiting a dropped load still gets it, and the
     * next request decodes again instead of finding a cancelled load. Nothing is closed either: the render
     * thread may still draw a dropped bitmap, so the garbage collector frees it once nothing refers to it.
     * The current theme's ornaments stay, as every page draws them.
     */
    fun trim(keep: Int = TRIM_KEEP): Job =
        scope.launch {
            lock.withLock { pages.trimToSize(keep) }
            hintNativeMemoryReleased()
        }

    /** The ornaments of [theme]. Every page needs them, so urgent. */
    suspend fun ornaments(theme: OrnamentTheme): PageOrnaments {
        val load =
            lock.withLock {
                ornaments.getOrPut(theme) { scope.async { decodeOrnaments(theme) }.also(::countAsUrgent) }
            }
        return awaitOrForget(load) { ornaments.remove(theme, load) }
    }

    /** One page's decode, shared by every request for it. Created and promoted under [lock]. */
    private inner class PageLoad(
        key: MaskKey,
        prefetch: Boolean,
    ) {
        private val urgent = MutableStateFlow(!prefetch)
        val masks: Deferred<PageLineMasks> = scope.async { decodePage(key, urgent) }

        init {
            if (!prefetch) countAsUrgent(masks)
        }

        fun makeUrgent() {
            if (urgent.value) return
            urgent.value = true
            countAsUrgent(masks)
        }
    }

    private fun countAsUrgent(load: Job) {
        urgentLoads.update { it + 1 }
        // Runs at once if the load has already finished; a failed or cancelled load counts as finished too, so
        // prefetches never wait for a load that will not end.
        load.invokeOnCompletion { urgentLoads.update { it - 1 } }
    }

    /** Waits until no urgent load is left, or until this prefetch has become urgent itself. */
    private suspend fun awaitTurn(urgent: StateFlow<Boolean>) {
        if (urgent.value) return
        combine(urgent, urgentLoads) { mine, others -> mine || others == 0 }.first { it }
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

    private suspend fun decodePage(
        key: MaskKey,
        urgent: StateFlow<Boolean>,
    ): PageLineMasks =
        coroutineScope {
            val masks =
                (1..Mushaf.LINES_PER_PAGE)
                    .map { line ->
                        async {
                            // Per line rather than per page: a prefetch already under way yields its lines not
                            // started yet to a page that became urgent meanwhile.
                            awaitTurn(urgent)
                            // One "decodePage" section per line image: the lines decode in parallel, on several
                            // threads, and a section cannot span the suspension that waits for them.
                            files.lineImage(key.page, line)?.let { bytes ->
                                traceSection("decodePage") { decodeMask(bytes) }
                            }
                        }
                    }.awaitAll()
            traceSection("stackLines") { stackMasks(key.page, masks, key.sample) }
        }

    private suspend fun decodeOrnaments(theme: OrnamentTheme): PageOrnaments =
        coroutineScope {
            // The night theme draws a bookmarked ayah on the plain night frame, so the outline is not needed.
            val needed = if (theme.night) Ornament.entries - Ornament.VERSE_MARKER_OUTLINE else Ornament.entries
            val decoded =
                needed.associateWith { name ->
                    async { files.ornamentImage(name, theme, decodeImage, remakeImage) }
                }

            suspend fun get(name: Ornament): ImageBitmap? = decoded.getValue(name).await()

            val verseMarker = get(Ornament.VERSE_MARKER)
            PageOrnaments(
                verseMarker = verseMarker,
                chapterHeader = get(Ornament.CHAPTER_HEADER),
                pageMarker = get(Ornament.PAGE_MARKER),
                quarterMarkerLeft = get(Ornament.QUARTER_MARKER_LEFT),
                quarterMarkerRight = get(Ornament.QUARTER_MARKER_RIGHT),
                badgeFrame = if (theme.night) verseMarker else get(Ornament.VERSE_MARKER_OUTLINE),
                bookmarkSymbol = get(Ornament.VERSE_MARKER_BOOKMARK_SYMBOL),
            )
        }

    /** A page decoded at one size: the two sizes of a page are two entries. */
    private data class MaskKey(
        val page: Int,
        val sample: Int,
    )

    private companion object {
        const val PAGE_CAPACITY = 5
        const val SPREAD_CAPACITY = 8
        const val TRIM_KEEP = 3
    }
}
