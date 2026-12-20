package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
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
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.PageTextMeasurer
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.SavedMark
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
 * @param zoom two fingers show the pages' text ([ReadingZoom]); `null` where the page stays printed.
 */
@Composable
internal fun MushafPager(
    position: ReaderPosition,
    pages: ReaderPages,
    images: PackImageCache,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    showSections: Boolean,
    tajweed: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    selection: PageSelection?,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageSelection) -> Unit,
    logger: Logger,
    modifier: Modifier = Modifier,
    margin: Dp = cutoutSide,
    onTapMarker: ((PageSelection) -> Unit)? = null,
    zoom: ReadingZoom? = null,
    reflowPages: ReflowPages? = null,
) {
    val ambientDirection = LocalLayoutDirection.current
    // One measurer for all pages: the marker numbers (286 glyphs) and titles repeat from page to page.
    val textMeasurer = rememberTextMeasurer(cacheSize = TEXT_LAYOUT_CACHE_SIZE)
    val measurer = remember(textMeasurer) { PageTextMeasurer(textMeasurer) }
    // The page the reader opened on reports the end of startup; read without observing, so turning pages does not
    // recompose the pager.
    LaunchedEffect(images, position.spread) { images.keepSpreads(position.spread) }
    val firstPage = remember(position) { Snapshot.withoutReadObservation { position.currentPage } + 1 }
    val reflow = rememberPageReflow(zoom, reflowPages)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val content: @Composable (Int, FacingSide?) -> Unit = { index, facing ->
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
                    selectedAyah = selection?.takeIf { it.page == number }?.hit?.ayah,
                    reportsFirstDraw = number == firstPage,
                    isCurrent = { position.shows(index) },
                    practice = practice,
                    onTap = onTap,
                    onLongPress = { hit -> onLongPress(PageSelection(number, hit)) },
                    onTapMarker = onTapMarker?.let { markerOn(number, it) },
                    logger = logger,
                    facing = facing,
                    onZoomIn = zoom?.let { z -> { z.stepBy(1, index) } },
                    reflow = reflow,
                )
            }
        }
        Box(modifier.fillMaxSize().zoomsPages(zoom, position)) {
            val list = position.list
            if (list == null) {
                HorizontalPager(
                    state = position.pager,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = practice == null,
                    beyondViewportPageCount = 1,
                    key = { it },
                ) { index ->
                    when {
                        !position.spread -> SideMargins(margin, onTap) { content(index, null) }

                        fitsSpread(
                            LocalWindowShape.current,
                        ) -> FacingPages(margin, onTap) { content(index * 2 + it, null) }

                        else -> CompactFacingPages(margin) { side, facing -> content(index * 2 + side, facing) }
                    }
                }
            } else {
                PageList(list, margin, onTap) { content(it, null) }
            }
        }
    }
}

/** The pages one under the other («التمرير العمودي», and while the pages scroll by themselves). */
@Composable
private fun PageList(
    list: LazyListState,
    margin: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    page: @Composable (index: Int) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Keep the full page in one list item even in landscape. A shorter viewport would give
        // each page its own vertical scroll and trap the gesture inside that page.
        val pageHeight = maxOf(maxHeight, maxWidth * PAGE_ASPECT_RATIO)
        val window = remember { LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f) }
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(), cacheWindow = window) {
            items(Mushaf.PAGE_COUNT) { index ->
                SideMargins(margin, onTap, Modifier.fillMaxWidth().height(pageHeight)) { page(index) }
            }
        }
    }
}

private const val PAGE_ASPECT_RATIO = 1.85f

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
    content: @Composable () -> Unit,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    // The page takes its own taps first; only those in the margins reach this one.
    val taps = if (margin > 0.dp) Modifier.pointerInput(Unit) { detectTapGestures { currentOnTap() } } else Modifier
    Box(modifier.fillMaxSize().then(taps).padding(horizontal = margin)) { content() }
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
    page: @Composable (side: Int) -> Unit,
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
        listOf(spread.rightPage, spread.leftPage).forEachIndexed { side, x ->
            Box(Modifier.absoluteOffset(x = x).width(spread.pageWidth).fillMaxHeight()) { page(side) }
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
    page: @Composable (side: Int, facing: FacingSide) -> Unit,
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
            Box(Modifier.absoluteOffset(x = x).width(half).fillMaxHeight()) { page(side, facing) }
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
    tajweed: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    selectedAyah: AyahKey?,
    reportsFirstDraw: Boolean,
    isCurrent: () -> Boolean,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    onTapMarker: ((AyahKey) -> Unit)?,
    logger: Logger,
    facing: FacingSide?,
    onZoomIn: (() -> Unit)?,
    reflow: PageReflow?,
) {
    // Both start from what is already loaded, so a page that comes back into composition (after the tafsir mode or
    // another screen) draws in its first frame instead of one blank frame later. Otherwise they start empty and
    // the page draws what it has as it arrives.
    val page by produceState<ReaderPage?>(pages.cached(number), number, pages) {
        value = pages.load(number)
    }
    val text = reflow?.let { rememberReflow(page, it.pages) }
    // While the text is read the printed page is not drawn, nor decoded unless it was already; a page whose text
    // cannot be read stays printed, whole.
    val printed = text == null || text is Reflowed.Missing
    // A page already on show keeps its tajweed colours as it gives way to the text; one turned to in the text loads
    // none it will not draw.
    val shownPrinted = remember(number) { reflow == null }
    val masks = rememberLineMasks(number, images, facing?.maskSample ?: 1, zoomed = !printed, isCurrent, logger)
    // Only this page's bookmarks and saved ayahs, so a change elsewhere leaves this page's drawing alone. Any
    // change builds a new map; `remember` compares its key by equality, so while this page's entries stay the
    // same the earlier map is kept, and MushafPageView, which compares the map by instance, skips.
    val bookmarksHere = rememberOnPage(page, bookmarkColors)
    val savedHere = rememberOnPage(page, savedMarks)
    if (reportsFirstDraw) {
        // Fully drawn once the page has its text, line images, ornaments and marker numbers.
        ReportFullyDrawnWhen(page != null && masks != null && ornaments != null && numbersFont != null)
    }
    val shown = (text as? Reflowed.Shown)?.let { it to reflow }
    // Keyed on text or page only: a new size changes the text in place, and as the zoom ends the text fades out as
    // it was rather than as a second printed page.
    updateTransition(shown, label = "reading zoom").Crossfade(
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        contentKey = { it != null },
    ) { textShown ->
        val (shownText, view) = textShown ?: (null to null)
        if (shownText != null && view != null) {
            ReflowPageView(
                reflow = shownText.reflow,
                page = shownText.page,
                zoom = view.zoom,
                scale = view.scale,
                font = view.font,
                current = isCurrent(),
                showSections = showSections,
                bookmarkColors = bookmarksHere,
                savedMarks = savedHere,
                selectedAyah = selectedAyah,
                onTap = onTap,
                onLongPress = onLongPress,
                onTapMarker = onTapMarker,
            )
        } else {
            PrintedPage(
                page = page,
                tajweed = tajweed && (printed || shownPrinted),
                masks = masks,
                ornaments = ornaments,
                numbersFont = numbersFont,
                measurer = measurer,
                showSections = showSections,
                bookmarkColors = bookmarksHere,
                savedMarks = savedHere,
                selectedAyah = selectedAyah,
                practice = practice,
                onTap = onTap,
                onLongPress = onLongPress,
                onTapMarker = onTapMarker,
                logger = logger,
                facing = facing,
                onZoomIn = onZoomIn,
            )
        }
    }
}

/** The line images of page [number], decoded at [sample]: those already decoded at once, the others as they come. */
@Composable
private fun rememberLineMasks(
    number: Int,
    images: PackImageCache,
    sample: Int,
    zoomed: Boolean,
    isCurrent: () -> Boolean,
    logger: Logger,
): PageLineMasks? {
    val masks by produceState(images.decodedLineMasks(number, sample), number, images, sample, zoomed) {
        // The text of the zoom draws no line images: the pages turned to while it shows decode theirs when it goes.
        if (zoomed && value == null) return@produceState
        // The page on screen decodes before its neighbours.
        value =
            attemptOrNull({ images.lineMasksInTurn(number, sample, isCurrent) }) { e ->
                logger.e(e) { "Could not decode the line images of page $number" }
            }
    }
    return masks
}

@Composable
private fun PrintedPage(
    page: ReaderPage?,
    tajweed: Boolean,
    masks: PageLineMasks?,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    measurer: PageTextMeasurer,
    showSections: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    selectedAyah: AyahKey?,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    onTapMarker: ((AyahKey) -> Unit)?,
    logger: Logger,
    facing: FacingSide?,
    onZoomIn: (() -> Unit)?,
) {
    Box(Modifier.fillMaxSize()) {
        val colored = if (tajweed) page?.let { rememberTajweedPage(it.page, logger) } else null
        MushafPageView(
            tajweed = colored,
            page = page,
            masks = masks,
            ornaments = ornaments,
            numbersFont = numbersFont,
            measurer = measurer,
            showSections = showSections,
            bookmarkColors = bookmarkColors,
            savedMarks = savedMarks,
            selectedAyah = selectedAyah,
            practice = practice,
            onTap = onTap,
            onLongPress = onLongPress,
            facing = facing,
            onTapMarker = onTapMarker,
            onZoomIn = onZoomIn,
        )
    }
}

/** A tap on the number of an ayah of page [number], as [select] takes it. */
private fun markerOn(
    number: Int,
    select: (PageSelection) -> Unit,
): (AyahKey) -> Unit = { ayah -> select(PageSelection(number, PageHit.Ayah(ayah))) }

/** The entries of [all] on [page], the same map as before while they stay equal ([onPage]). */
@Composable
private fun <V> rememberOnPage(
    page: ReaderPage?,
    all: Map<AyahKey, V>,
): Map<AyahKey, V> {
    val onPage = remember(page, all) { all.onPage(page) }
    return remember(onPage) { onPage }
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
