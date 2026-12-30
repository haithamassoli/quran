package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_settings
import com.haithamassoli.aywabayan.ui.resources.reader_open_index
import com.haithamassoli.aywabayan.ui.resources.reader_open_settings
import com.haithamassoli.aywabayan.ui.resources.search_open

/**
 * The reader's bars in a wide window or a short one ([ReaderChrome.rails]): the top bar and the floating toolbar
 * stand up as rails at the left and the right edge, in the lower part of the window where the thumbs rest when it is
 * held with two hands ([railBand]). They take the toolbar's colours, shadow and rounded ends, and slide in and out
 * from their edge with the motion the bars use, following the same visibility. Each side holds small rails grouped by
 * what they are for, apart, so that a glance tells them apart:
 *
 * - At the right, on the drawer's side: «الفهرس» in the corner, where the top bar has it, over «البحث» and
 *   «الإعدادات», which leave the page; below, under the right thumb, the mode alone ([ModeRailButton], with the tajweed
 *   key or the tafsir picker after it), the one coloured button of its side.
 * - At the left: the page, «ص ١» over a vertical page slider, page 1 at the top; below, under the left thumb, the
 *   tools of the toolbar ([barTools]) and «استماع» last, filled as there. A phone on its side is too low for a button
 *   each and a slider a finger can aim along ([foldsTools]), so they wait behind ⋯ ([ToolsMenu]), as in the toolbar.
 *   While the slider is dragged, its preview card shows beside the rails, over the page rather than over them.
 *
 * A cover screen is too narrow for both sides: they stack at its right edge, clear of the rounded corners
 * ([coverBand]), what opens above and what moves through the mushaf below, under the right thumb, the tools behind ⋯.
 *
 * Everything here is placed from the window's left edge, as [railBand] and [sessionSpan] count, so the layout is
 * forced left to right and each rail gives the app's direction back to its buttons and the card.
 *
 * @param running a recitation or the automatic scroll runs: listening takes its lighter colours, as in the toolbar.
 * @param modeButton the mode, [ModeRailButton], and the buttons that go with it, each of which closes the tools.
 */
@Composable
internal fun ReaderRails(
    chrome: ReaderChrome,
    visible: Boolean,
    position: ReaderPosition,
    guide: PageGuide?,
    actions: ReaderActions,
    running: Boolean,
    openSearch: () -> Unit,
    openSettings: () -> Unit,
    onNavigateToPage: (Int) -> Unit,
    popups: ReaderPopups,
    modeButton: @Composable (tools: RailTools) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val edges = railEdges()
    val shape = LocalWindowShape.current
    val height = shape.size.height
    var previewPage by remember { mutableStateOf<Int?>(null) }
    val tools = rememberRailTools(chrome, visible, actions)
    popups.Track(tools.open)
    val between = shape.size.width - railRoom(edges.left) - railRoom(edges.right)
    val parts =
        RailParts(
            direction = direction,
            pageNumber = {
                PageNumber(previewPage ?: (position.currentPage + 1), Modifier.padding(top = 8.dp, bottom = 4.dp))
            },
            slider = { space ->
                SurahTickSlider(
                    position.currentPage + 1,
                    guide,
                    { previewPage },
                    { page ->
                        tools.close()
                        previewPage = page
                    },
                    onNavigateToPage,
                    space,
                    vertical = true,
                )
            },
            preview = {
                previewPage?.let { page ->
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        Box(Modifier.fadesIn()) { PagePreviewCard(page, guide, minOf(PreviewWidth, between)) }
                    }
                }
            },
            leaves = { LeavingButtons(tools, actions.index, openSearch, openSettings) },
            mode = { modeButton(tools) },
            tools = tools,
            listen = { ListenButton(running, tools.closingBefore(actions.listen)) },
        )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize()) {
            if (tools.open) ClosedByTapOrBack(position, tools::close)
            if (chrome == ReaderChrome.COVER_RAILS) {
                CoverRails(visible, coverBand(height, edges.top, edges.bottom), edges.right, parts)
            } else {
                // The row of the session has the foot of such a window to itself ([sessionSpan]).
                val row = if (running && tooLowToStack(shape)) sessionBarHeight() + RailGap else 0.dp
                val foot = height - edges.bottom - FloatingBarMargin - row
                val band = railBand(height, edges.top + FloatingBarMargin, foot)
                SideRails(visible, band, edges, parts)
            }
        }
    }
}

/** What leaves the page: the index, search and the settings. */
@Composable
private fun LeavingButtons(
    tools: RailTools,
    openIndex: () -> Unit,
    openSearch: () -> Unit,
    openSettings: () -> Unit,
) {
    val index = tools.closingBefore(openIndex)
    val search = tools.closingBefore(openSearch)
    val settings = tools.closingBefore(openSettings)
    ToolbarButton(Res.drawable.ic_index, Res.string.reader_open_index, index, tint = true)
    ToolbarButton(Res.drawable.ic_search, Res.string.search_open, search, tint = true)
    ToolbarButton(Res.drawable.ic_settings, Res.string.reader_open_settings, settings, tint = true)
}

/** The pieces both arrangements of the rails are made of. */
private class RailParts(
    val direction: LayoutDirection,
    val pageNumber: @Composable () -> Unit,
    val slider: @Composable (Modifier) -> Unit,
    val preview: @Composable () -> Unit,
    /** What opens over the page and leaves it: the index, search and settings. */
    val leaves: @Composable () -> Unit,
    val mode: @Composable () -> Unit,
    val tools: RailTools,
    val listen: @Composable () -> Unit,
)

@Composable
private fun SideRails(
    visible: Boolean,
    band: RailBand,
    edges: RailEdges,
    parts: RailParts,
) {
    // Anchored, the groups end at the band's lower edge, under the thumbs; otherwise they are centred in it.
    val lower = if (band.anchored) Alignment.Bottom else Alignment.CenterVertically
    Box(Modifier.fillMaxWidth().padding(top = band.top).height(band.height)) {
        RailVisibility(visible, fromLeft = true, Modifier.align(Alignment.CenterStart)) {
            Row(
                Modifier.padding(start = edges.left + FloatingBarMargin).height(band.height),
                horizontalArrangement = Arrangement.spacedBy(RailGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(RailGroupGap, lower),
                ) {
                    Rail(parts.direction, Modifier.weight(1f, fill = false)) {
                        parts.pageNumber()
                        parts.slider(
                            Modifier.weight(1f, fill = false).padding(bottom = SliderEnd).heightIn(max = SliderLength),
                        )
                    }
                    Rail(parts.direction) {
                        parts.tools.Buttons()
                        parts.listen()
                    }
                }
                parts.preview()
            }
        }
        parts.tools.Menu(
            fromRight = false,
            Modifier
                .align(Alignment.BottomStart)
                .absolutePadding(left = edges.left + FloatingBarMargin + RailWidth + RailGap),
        )
        RailVisibility(visible, fromLeft = false, Modifier.align(Alignment.CenterEnd)) {
            Column(
                Modifier.padding(end = edges.right + FloatingBarMargin).fillMaxHeight(),
                horizontalAlignment = Alignment.End,
            ) {
                // What leaves the page: on its own in the upper corner, away from the thumb.
                Rail(parts.direction) { parts.leaves() }
                Spacer(Modifier.weight(1f).heightIn(min = RailGroupGap))
                Rail(parts.direction) { parts.mode() }
            }
        }
    }
}

/**
 * Both sides at the right edge of a cover screen: what opens over the page, the mode, and under the thumb the page,
 * the tools and listening. The slider takes the height that is left.
 */
@Composable
private fun CoverRails(
    visible: Boolean,
    band: RailBand,
    rightInset: Dp,
    parts: RailParts,
) {
    Box(Modifier.fillMaxWidth().padding(top = band.top).height(band.height)) {
        RailVisibility(visible, fromLeft = false, Modifier.align(Alignment.CenterEnd)) {
            Column(
                Modifier.padding(end = rightInset + FloatingBarMargin).heightIn(max = band.height),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(CoverRailSpacing),
            ) {
                Rail(parts.direction) { parts.leaves() }
                Rail(parts.direction) { parts.mode() }
                Row(
                    Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(RailGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    parts.preview()
                    Rail(parts.direction) {
                        parts.pageNumber()
                        parts.slider(Modifier.weight(1f, fill = false).heightIn(max = SliderLength))
                        RailDivider()
                        parts.tools.Buttons()
                        parts.listen()
                    }
                }
            }
        }
        parts.tools.Menu(
            fromRight = true,
            Modifier
                .align(Alignment.BottomEnd)
                .absolutePadding(right = rightInset + FloatingBarMargin + RailWidth + RailGap),
        )
    }
}

/** Slides in from its own edge and out to it, with the motion of the top and bottom bars ([BarVisibility]). */
@Composable
internal fun RailVisibility(
    visible: Boolean,
    fromLeft: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val side = if (fromLeft) -1 else 1
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInHorizontally(motion.defaultSpatialSpec()) { side * it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutHorizontally(motion.defaultSpatialSpec()) { side * it } + fadeOut(motion.defaultEffectsSpec()),
    ) { content() }
}

/** One rail: the floating toolbar stood on its end. Taps on it never reach the page, where a tap toggles the bars. */
@Composable
private fun Rail(
    direction: LayoutDirection,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Column(
            modifier
                .width(RailWidth)
                .floatingBar()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

@Composable
private fun RailDivider() {
    HorizontalDivider(
        Modifier.padding(vertical = 2.dp).width(28.dp),
        color = AyWaBayanThemeTokens.colors.separator,
    )
}

/**
 * The controls of a running session in a window with rails: the toolbar's row alone, floating at the foot of the
 * window, where it stays while the rails hide. It keeps between the rails, and in the left half of two panes, so it
 * crosses neither a rail nor the fold ([sessionSpan]).
 */
@Composable
internal fun SessionRow(
    chrome: ReaderChrome,
    session: SessionControls?,
    position: ReaderPosition,
) {
    val direction = LocalLayoutDirection.current
    val shape = LocalWindowShape.current
    val edges = railEdges()
    val span =
        sessionSpan(chrome, shape.size.width, seamStart(shape), edges.left, edges.right, tooLowToStack(shape))
    // A row that slides away keeps what it showed: nothing disappears under the finger.
    val held = remember { HeldSession() }
    if (session != null) held.session = session
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize()) {
            if (session?.opened() == true) ClosedByTapOrBack(position, session.close)
            BarVisibility(
                visible = session != null,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = span.start)
                        .width(span.endInclusive - span.start),
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(bottom = edges.bottom + FloatingBarMargin),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        Box(
                            Modifier
                                .widthIn(max = MaxBarWidth)
                                .fillMaxWidth()
                                .floatingBar()
                                // Inset from the rounded ends, as in the toolbar.
                                .padding(horizontal = 4.dp),
                        ) { held.session?.content(null) }
                    }
                }
            }
        }
    }
}

/**
 * The room the rails take at the left and the right edge of the window, for what must stay readable beside them
 * while they show, such as the cards of the tafsir mode, where they never hide. Zero without rails.
 */
@Composable
internal fun railsPadding(): PaddingValues {
    val chrome = readerChrome(LocalWindowShape.current)
    if (!chrome.rails) return PaddingValues()
    val edges = railEdges()
    return PaddingValues.Absolute(
        left = if (chrome == ReaderChrome.RAILS) railRoom(edges.left) else edges.left,
        right = railRoom(edges.right),
    )
}

/**
 * What the rails cover of a page that starts [left] from the window's left edge and ends [right] from its right one,
 * for what must be read and pressed over the page. Zero at the side of a page that no rail stands over.
 */
@Composable
internal fun railsOver(
    left: Dp,
    right: Dp,
): PaddingValues {
    val rails = railsPadding()
    return PaddingValues.Absolute(
        left = (rails.calculateLeftPadding(LayoutDirection.Ltr) - left).coerceAtLeast(0.dp),
        right = (rails.calculateRightPadding(LayoutDirection.Ltr) - right).coerceAtLeast(0.dp),
    )
}

private class HeldSession {
    var session: SessionControls? = null
}

/**
 * What the system takes at each edge, counted from the left whatever the layout direction. The sides take a notch
 * or a Dynamic Island in landscape and a navigation bar turned to the side; the top and the bottom the status and
 * navigation bars, kept while they hide so the rails do not jump as they slide.
 */
internal class RailEdges(
    val left: Dp,
    val right: Dp,
    val top: Dp,
    val bottom: Dp,
)

@Composable
internal fun railEdges(): RailEdges {
    val sides = WindowInsets.displayCutout.union(WindowInsets.stableNavigationBars)
    val top = WindowInsets.stableStatusBars
    val bottom = WindowInsets.stableNavigationBars
    return with(LocalDensity.current) {
        RailEdges(
            left = sides.getLeft(this, LayoutDirection.Ltr).toDp(),
            right = sides.getRight(this, LayoutDirection.Ltr).toDp(),
            top = top.getTop(this).toDp(),
            bottom = bottom.getBottom(this).toDp(),
        )
    }
}

/** The longest the vertical page slider grows: longer, and the rail would reach the top of a tablet. */
private val SliderLength = 240.dp

/** Under the slider that ends a rail: on page 604 its wide handle stands above the round end, not across it. */
private val SliderEnd = 10.dp

/** Between the two rails of a cover screen. */
private val CoverRailSpacing = 12.dp

/** Between the groups of one side: enough to read them as apart, little enough to keep each under its thumb. */
private val RailGroupGap = 12.dp
