package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.sideRoom
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.PageTextMeasurer
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.SavedMark
import com.haithamassoli.aywabayan.ui.reader.rendering.TintedAyahs
import com.haithamassoli.aywabayan.ui.similar.SimilarMarks
import kotlin.math.abs

/**
 * Both reading directions use the same cached drawings and hit targets. Index i is page i + 1.
 * Horizontal turns precompose one neighbour on each side, a pair of pages in a wide window. The list uses a viewport-sized cache window.
 *
 * @param bookmarkColors the bookmarked ayahs of the whole mushaf and their colours; each page picks its own.
 * @param savedMarks the favorites and noted ayahs of the whole mushaf; each page picks its own.
 * @param onTapMarker opens the actions of the ayah whose number was tapped; `null` where a tap on a number toggles
 *   the bars like any other ([MushafPageView]).
 * @param margin kept from the left and the right edge of each page ([cutoutSide] for a pager across the window).
 * @param followed the word the reader is reciting ([VoiceFollow.following]), tinted on its page and kept in view
 *   there. Asked by the pages as they draw, so that none is composed again for a word.
 * @param similar the words underlined on every page ([MushafPageView]).
 * @param surahs what a press on a surah's name does ([MushafPageView]).
 */
@Composable
internal fun MushafPager(
    position: ReaderPosition,
    pages: ReaderPages,
    images: PackImageCache,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    showSections: Boolean,
    tajweed: TajweedFocus?,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    tinted: (page: Int) -> TintedAyahs,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageSelection) -> Unit,
    logger: Logger,
    modifier: Modifier = Modifier,
    margin: Dp = cutoutSide,
    onTapMarker: ((PageSelection) -> Unit)? = null,
    followed: (() -> WordRef?)? = null,
    similar: SimilarMarks? = null,
    surahs: SurahPresses? = null,
) {
    val ambientDirection = LocalLayoutDirection.current
    // One measurer for all pages: the marker numbers (286 glyphs) and titles repeat from page to page.
    val measurer = rememberTextMeasurer(TEXT_LAYOUT_CACHE_SIZE).let { remember(it) { PageTextMeasurer(it) } }
    LaunchedEffect(images, position.spread) { images.keepSpreads(position.spread) }
    // The page the reader opened on reports the end of startup; read without observing, so turning pages does not
    // recompose the pager.
    val firstPage = remember(position) { Snapshot.withoutReadObservation { position.currentPage } + 1 }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val content: @Composable (Int, FacingSide?, PaddingValues) -> Unit = { index, facing, covered ->
            val number = index + 1
            CompositionLocalProvider(LocalLayoutDirection provides ambientDirection) {
                PageContent(
                    number = number,
                    pages = pages,
                    images = images,
                    ornaments = ornaments,
                    numbersFont = numbersFont,
                    measurer = measurer,
                    showSections = showSections,
                    tajweed = tajweed,
                    bookmarkColors = bookmarkColors,
                    savedMarks = savedMarks,
                    tinted = tinted(number),
                    reportsFirstDraw = number == firstPage,
                    order = { position.order(index) },
                    practice = practice,
                    onTap = onTap,
                    onLongPress = { hit -> onLongPress(PageSelection(number, hit)) },
                    onTapMarker =
                        onTapMarker?.let { select ->
                            { ayah: AyahKey -> select(PageSelection(number, PageHit.Ayah(ayah))) }
                        },
                    logger = logger,
                    facing = facing,
                    covered = covered,
                    followed = followed,
                    revealFollowed = { position.shows(index) && !position.moving },
                    similar = similar,
                    surahs = surahs,
                )
            }
        }
        val list = position.list
        if (list == null) {
            HorizontalPager(
                state = position.pager,
                modifier = modifier.unmeasuredWithoutWidth().fillMaxSize(),
                // The memorization keeps its page under the finger, but a passage may go on to the next one.
                userScrollEnabled = practice == null || practice.listen.browsing,
                beyondViewportPageCount = 1,
                key = { it },
            ) { index ->
                if (position.spread) {
                    Spread(margin, onTap) { side, half, room -> content(index * 2 + side, half, room) }
                } else {
                    SideMargins(margin, onTap) { content(index, null, it) }
                }
            }
        } else {
            PageList(list, position, margin, onTap, modifier) { index, covered -> content(index, null, covered) }
        }
    }
}

/**
 * Leaves the pager as it is while it has no width. Pages of no width never fill the window, so a pager measured then
 * goes through all the pages after the current one and ends on the last, page 604. It happens as a phone turns on its
 * side in memorization: iOS widens the window over several frames, while [practicePadding] already keeps the page
 * clear of the panel of the final width, which is more than the whole width of the first frames.
 */
private fun Modifier.unmeasuredWithoutWidth(): Modifier =
    layout { measurable, constraints ->
        if (constraints.maxWidth == 0) {
            layout(0, constraints.minHeight) {}
        } else {
            val pager = measurable.measure(constraints)
            layout(pager.width, pager.height) { pager.place(0, 0) }
        }
    }

/** The pages one under the other («عمودية», and while the pages scroll by themselves). */
@Composable
private fun PageList(
    list: LazyListState,
    position: ReaderPosition,
    margin: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    page: @Composable (index: Int, covered: PaddingValues) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Keep the full page in one list item even in landscape. A shorter viewport would give
        // each page its own vertical scroll and trap the gesture inside that page.
        val sides = maxOf(margin, sideRoom(maxWidth, ScrolledPageWidth))
        val pageHeight = maxOf(maxHeight, minOf(maxWidth, ScrolledPageWidth) * PAGE_ASPECT_RATIO)
        val height = with(LocalDensity.current) { pageHeight.roundToPx() }
        // Runs before the list below is measured: the list is composed as its window is.
        SideEffect {
            val index = list.firstVisibleItemIndex
            val offset = position.placeInPage.resized(index, list.firstVisibleItemScrollOffset, height)
            if (offset != null) list.requestScrollToItem(index, offset)
        }
        val window = remember { LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f) }
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(), cacheWindow = window) {
            items(Mushaf.PAGE_COUNT) { index ->
                SideMargins(sides, onTap, Modifier.fillMaxWidth().height(pageHeight)) { page(index, it) }
            }
        }
    }
}

private const val PAGE_ASPECT_RATIO = 1.85f

/**
 * The widest a page is drawn where it scrolls. As wide as a tablet on its side it would show six of its fifteen lines,
 * under the rails, from a 1440 pixel image drawn at almost twice its size; here most of the page shows, clear of the
 * rails, one pixel of the image to one of an iPad's.
 */
private val ScrolledPageWidth = 720.dp

/**
 * One page, kept [margin] away from the left and the right edge ([cutoutSide]). The margins belong to the pager's
 * item, not around the pager, so a swipe that starts there still turns the page and a tap there still toggles the
 * bars.
 */
@Composable
private fun SideMargins(
    margin: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (covered: PaddingValues) -> Unit,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    // The page takes its own taps first; only those in the margins reach this one.
    val taps = if (margin > 0.dp) Modifier.pointerInput(Unit) { detectTapGestures { currentOnTap() } } else Modifier
    Box(modifier.fillMaxSize().then(taps).padding(horizontal = margin)) { content(railsOver(margin, margin)) }
}

/** Two facing pages, as the window has room for them. Side 0, the odd page, is on the right. */
@Composable
private fun Spread(
    margin: Dp,
    onTap: () -> Unit,
    page: @Composable (side: Int, facing: FacingSide?, covered: PaddingValues) -> Unit,
) {
    if (fitsSpread(LocalWindowShape.current)) {
        FacingPages(margin, onTap) { side, room -> page(side, null, room) }
    } else {
        CompactFacingPages(margin, page)
    }
}

/**
 * An open mushaf: both pages meet at the spine, and the rest of a wide window stays empty at the outer edges, where
 * a tap still toggles the bars. Side 0, the odd page, is on the right. On a folding screen the spine is the fold
 * ([seam]), wherever it lies, and each page keeps a gutter from it, so no line runs over the crease ([spreadLayout]).
 *
 * The pages are placed from the left edge, in the window's coordinates of the fold; the pager's items span the
 * window. Should they not, the pair is centred as on a tablet. Where two rails stand at the outer edges, the pages
 * make room for them when it costs them little.
 */
@Composable
private fun FacingPages(
    margin: Dp,
    onTap: () -> Unit,
    page: @Composable (side: Int, covered: PaddingValues) -> Unit,
) {
    val shape = LocalWindowShape.current
    val seam = spreadSeam(shape)
    val railRoom = if (readerChrome(shape) == ReaderChrome.RAILS) railRoom(0.dp) else 0.dp
    val currentOnTap by rememberUpdatedState(onTap)
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { currentOnTap() } },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val spansWindow = abs((maxWidth - shape.size.width).value) < 1f
        val spread = spreadLayout(maxWidth, maxHeight, seam?.takeIf { spansWindow }, margin, railRoom)
        val width = maxWidth
        listOf(spread.rightPage, spread.leftPage).forEachIndexed { side, x ->
            Box(Modifier.absoluteOffset(x = x).width(spread.pageWidth).fillMaxHeight()) {
                page(side, railsOver(left = x, right = width - x - spread.pageWidth))
            }
        }
    }
}

/**
 * Two facing pages on a phone on its side ([fitsCompactSpread]): each fills its half of the window, its lines against
 * the spine and its header and footer in the margin outside them ([FacingSide]), so a tap or a swipe anywhere on the
 * half reaches the page. Side 0, the odd page, is on the right.
 */
@Composable
private fun CompactFacingPages(
    margin: Dp,
    page: @Composable (side: Int, facing: FacingSide, covered: PaddingValues) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        val half = maxWidth / 2
        val density = LocalDensity.current
        val sides =
            remember(margin, half, maxHeight, density) {
                // Both pages are the same size: the right one tells how small their masks may be.
                val sample =
                    with(density) {
                        val right = FacingSide(isRight = true, CompactSpreadGutter, margin)
                        PageGeometry.lineMaskSample(
                            facingGeometry(half.roundToPx(), maxHeight.roundToPx(), right).imageWidth,
                        )
                    }
                listOf(true, false).map { isRight -> FacingSide(isRight, CompactSpreadGutter, margin, sample) }
            }
        sides.forEachIndexed { side, facing ->
            val x = if (facing.isRight) half else 0.dp
            Box(Modifier.absoluteOffset(x = x).width(half).fillMaxHeight()) {
                page(side, facing, railsOver(left = x, right = half - x))
            }
        }
    }
}

@Composable
private fun PageContent(
    number: Int,
    pages: ReaderPages,
    images: PackImageCache,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    measurer: PageTextMeasurer,
    showSections: Boolean,
    tajweed: TajweedFocus?,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    tinted: TintedAyahs,
    reportsFirstDraw: Boolean,
    order: () -> Int,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    onTapMarker: ((AyahKey) -> Unit)?,
    logger: Logger,
    facing: FacingSide?,
    covered: PaddingValues,
    followed: (() -> WordRef?)?,
    revealFollowed: () -> Boolean,
    similar: SimilarMarks?,
    surahs: SurahPresses?,
) {
    // Both start from what is already loaded, so a page that comes back into composition (after the tafsir mode or
    // another screen) draws in its first frame instead of one blank frame later. Otherwise they start empty and
    // the page draws what it has as it arrives.
    val page by produceState<ReaderPage?>(pages.cached(number), number, pages) {
        value = pages.load(number)
    }
    val sample = facing?.maskSample ?: 1
    val currentOrder by rememberUpdatedState(order)
    val masks by produceState<PageLineMasks?>(images.decodedLineMasks(number, sample), number, images, sample) {
        // The page on screen decodes before its neighbours.
        value =
            attemptOrNull({ images.lineMasksInTurn(number, sample) { currentOrder() == 0 } }) { e ->
                logger.e(e) { "Could not decode the line images of page $number" }
            }
    }
    // Only this page's bookmarks and saved ayahs, so a change elsewhere leaves this page's drawing alone. Any
    // change builds a new map; `remember` compares its key by equality, so while this page's entries stay the
    // same the earlier map is kept, and MushafPageView, which compares the map by instance, skips.
    val bookmarksOnPage = remember(page, bookmarkColors) { bookmarkColors.onPage(page) }
    val bookmarksHere = remember(bookmarksOnPage) { bookmarksOnPage }
    val savedOnPage = remember(page, savedMarks) { savedMarks.onPage(page) }
    val savedHere = remember(savedOnPage) { savedOnPage }
    if (reportsFirstDraw) {
        // Fully drawn once the page has its text, line images, ornaments and marker numbers.
        val decorated by remember(page, ornaments) {
            derivedStateOf { page?.let { ornaments?.areReadyFor(it.page) } ?: false }
        }
        ReportFullyDrawnWhen(decorated && masks != null && numbersFont != null)
    }
    MushafPageView(
        page = page,
        tajweed = tajweed,
        covered = covered,
        order = order,
        masks = masks,
        ornaments = ornaments,
        numbersFont = numbersFont,
        measurer = measurer,
        showSections = showSections,
        bookmarkColors = bookmarksHere,
        savedMarks = savedHere,
        tinted = tinted,
        practice = practice,
        onTap = onTap,
        onLongPress = onLongPress,
        facing = facing,
        onTapMarker = onTapMarker,
        followed = followed,
        revealFollowed = revealFollowed,
        similar = similar,
        surahs = surahs,
    )
}

/** The entries of this map that belong to the ayahs of [page]; empty while the page loads. */
private fun <V> Map<AyahKey, V>.onPage(page: ReaderPage?): Map<AyahKey, V> =
    if (isEmpty()) {
        emptyMap()
    } else {
        page
            ?.page
            ?.ayahs
            ?.mapNotNull { ayah -> get(ayah.key)?.let { ayah.key to it } }
            ?.toMap()
            .orEmpty()
    }

/**
 * Layouts kept by the shared text measurer. The markers of the whole mushaf use 286 distinct number glyphs (about
 * 10 a page, up to 40), and each page adds a few titles and its page number, which rarely repeat. Room for every
 * glyph plus about two dozen pages of titles leaves a new page about two texts to measure, the ones that are new
 * to it; with 64 layouts it measured about 9 to 14, as the glyphs pushed each other out. Each layout is one short
 * line of one to a few words.
 */
private const val TEXT_LAYOUT_CACHE_SIZE = 384
