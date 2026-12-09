package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.ui.pack.PackImageCache
import io.github.haithamassoli44.quran.ui.pack.PageLineMasks
import io.github.haithamassoli44.quran.ui.pack.PageOrnaments
import kotlinx.coroutines.CancellationException

/**
 * The 604 pages, full screen, read right to left like a printed mushaf: page 1 is the rightmost page and a
 * swipe from left to right turns to the next page. Pager index `i` is page `i + 1`.
 *
 * One page on each side is composed ahead of time, so its data and line masks are loaded and decoded (in the
 * background) before it scrolls into view.
 */
@Composable
internal fun MushafPager(
    state: PagerState,
    viewModel: ReaderViewModel,
    images: PackImageCache,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    showSections: Boolean,
    selection: PageSelection?,
    onTap: () -> Unit,
    onLongPress: (PageSelection) -> Unit,
    logger: Logger,
    modifier: Modifier = Modifier,
) {
    val ambientDirection = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HorizontalPager(
            state = state,
            modifier = modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { it },
        ) { index ->
            val number = index + 1
            CompositionLocalProvider(LocalLayoutDirection provides ambientDirection) {
                PageContent(
                    number = number,
                    viewModel = viewModel,
                    images = images,
                    ornaments = ornaments,
                    numbersFont = numbersFont,
                    showSections = showSections,
                    selectedAyah = selection?.takeIf { it.page == number }?.hit?.ayah,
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
    viewModel: ReaderViewModel,
    images: PackImageCache,
    ornaments: PageOrnaments?,
    numbersFont: FontFamily?,
    showSections: Boolean,
    selectedAyah: AyahKey?,
    onTap: () -> Unit,
    onLongPress: (PageHit) -> Unit,
    logger: Logger,
) {
    val page by produceState<ReaderPage?>(null, number, viewModel) { value = viewModel.loadPage(number) }
    val masks by produceState<PageLineMasks?>(null, number, images) {
        value =
            try {
                images.lineMasks(number)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e(e) { "Could not decode the line images of page $number" }
                null
            }
    }
    MushafPageView(
        page = page,
        masks = masks,
        ornaments = ornaments,
        numbersFont = numbersFont,
        showSections = showSections,
        selectedAyah = selectedAyah,
        onTap = onTap,
        onLongPress = onLongPress,
    )
}
