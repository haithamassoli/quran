package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.PageTextMeasurer
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import kotlinx.coroutines.CancellationException

/**
 * The 604 pages, full screen, read right to left like a printed mushaf: page 1 is the rightmost page and a
 * swipe from left to right turns to the next page. Pager index `i` is page `i + 1`.
 *
 * One page on each side is composed ahead of time, so its data and line masks are loaded and decoded (in the
 * background) before it scrolls into view.
 *
 * @param bookmarkColors the bookmarked ayahs of the whole mushaf and their colours; each page picks its own.
 */
@Composable
internal fun MushafPager(
    state: PagerState,
    pages: ReaderPages,
    images: PackImageCache,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    showSections: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    selection: PageSelection?,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageSelection) -> Unit,
    logger: Logger,
    modifier: Modifier = Modifier,
) {
    val ambientDirection = LocalLayoutDirection.current
    // One measurer for all pages: the marker numbers (286 glyphs) and titles repeat from page to page.
    val textMeasurer = rememberTextMeasurer(cacheSize = TEXT_LAYOUT_CACHE_SIZE)
    val measurer = remember(textMeasurer) { PageTextMeasurer(textMeasurer) }
    // The page the reader opened on reports the end of startup; read without observing, so turning pages does not
    // recompose the pager.
    val firstPage = remember(state) { Snapshot.withoutReadObservation { state.currentPage } + 1 }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        // A stroke can start on the outermost word. Keep it outside the system back gesture area.
        val viewport =
            if (practice == null) {
                modifier
            } else {
                modifier.windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal))
            }
        HorizontalPager(
            state = state,
            modifier = viewport.fillMaxSize(),
            userScrollEnabled = practice == null,
            beyondViewportPageCount = 1,
            key = { it },
        ) { index ->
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
                    bookmarkColors = bookmarkColors,
                    selectedAyah = selection?.takeIf { it.page == number }?.hit?.ayah,
                    reportsFirstDraw = number == firstPage,
                    isCurrent = { state.currentPage == index },
                    practice = practice,
                    onTap = onTap,
                    onLongPress = { hit -> onLongPress(PageSelection(number, hit)) },
                    logger = logger,
                )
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
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    selectedAyah: AyahKey?,
    reportsFirstDraw: Boolean,
    isCurrent: () -> Boolean,
    practice: Memorization?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    logger: Logger,
) {
    // Both start from what is already loaded, so a page that comes back into composition (after the tafsir mode or
    // another screen) draws in its first frame instead of one blank frame later. Otherwise they start empty and
    // the page draws what it has as it arrives.
    val page by produceState<ReaderPage?>(pages.cached(number), number, pages) {
        value = pages.load(number)
    }
    val masks by produceState<PageLineMasks?>(images.decodedLineMasks(number), number, images) {
        value =
            try {
                // The page on screen decodes before its neighbours.
                images.lineMasksInTurn(number, isCurrent)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e(e) { "Could not decode the line images of page $number" }
                null
            }
    }
    // Only this page's bookmarks, so moving a bookmark elsewhere leaves this page's drawing alone. Any bookmark
    // change builds a new map; `remember` compares its key by equality, so while this page's bookmarks stay the
    // same the earlier map is kept, and MushafPageView, which compares the map by instance, skips.
    val bookmarksOnPage =
        remember(page, bookmarkColors) {
            page
                ?.page
                ?.ayahs
                ?.mapNotNull { ayah -> bookmarkColors[ayah.key]?.let { ayah.key to it } }
                ?.toMap()
                .orEmpty()
        }
    val bookmarksHere = remember(bookmarksOnPage) { bookmarksOnPage }
    if (reportsFirstDraw) {
        // Fully drawn once the page has its text, line images, ornaments and marker numbers.
        ReportFullyDrawnWhen(page != null && masks != null && ornaments != null && numbersFont != null)
    }
    MushafPageView(
        page = page,
        masks = masks,
        ornaments = ornaments,
        numbersFont = numbersFont,
        measurer = measurer,
        showSections = showSections,
        bookmarkColors = bookmarksHere,
        selectedAyah = selectedAyah,
        practice = practice,
        onTap = onTap,
        onLongPress = onLongPress,
    )
}

/**
 * Layouts kept by the shared text measurer. The markers of the whole mushaf use 286 distinct number glyphs (about
 * 10 a page, up to 40), and each page adds a few titles and its page number, which rarely repeat. Room for every
 * glyph plus about two dozen pages of titles leaves a new page about two texts to measure, the ones that are new
 * to it; with 64 layouts it measured about 9 to 14, as the glyphs pushed each other out. Each layout is one short
 * line of one to a few words.
 */
private const val TEXT_LAYOUT_CACHE_SIZE = 384
