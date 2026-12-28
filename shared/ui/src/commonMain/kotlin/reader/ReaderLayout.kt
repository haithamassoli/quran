package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape

/**
 * Where the reader puts its controls and its pages for the shape of its window ([WindowShape]). Everything here is a
 * function of sizes in dp, so the rules are tested without a screen; the composables of [ReaderRails],
 * [ReaderBottomBar] and [MushafPager] only place what these return.
 *
 * Window coordinates apply directly: the reader fills its window from edge to edge. X is counted from the window's
 * left edge whatever the layout direction, as [WindowShape.spine] is.
 */
internal enum class ReaderChrome {
    /** A phone held upright, as the reader always was: the top bar and the floating toolbar at the foot. */
    BARS,

    /**
     * A wide window: a rail at each side, in the lower part where the thumbs rest when it is held with two hands.
     * The right one, on the drawer's side, opens; the left one moves through the mushaf and starts what runs on it.
     */
    RAILS,

    /** A short window too narrow for two rails, a folding phone's cover screen: both rails at the right edge. */
    COVER_RAILS,

    /** Bent along a horizontal fold and standing on its lower half: the page above the fold, the toolbar below. */
    TABLETOP,
    ;

    val rails: Boolean get() = this == RAILS || this == COVER_RAILS
}

/** What the reader shows outside memorization, which lays out its own controls ([practiceLayout]). */
internal fun readerChrome(shape: WindowShape): ReaderChrome =
    when {
        shape.tabletop -> ReaderChrome.TABLETOP
        !shape.sideBars -> ReaderChrome.BARS
        shape.widthClass == WindowShape.WidthClass.COMPACT && !tooLowToStack(shape) -> ReaderChrome.COVER_RAILS
        else -> ReaderChrome.RAILS
    }

/**
 * A narrow window too low for the two rails of a cover screen above each other, where the last button, «استماع», fell
 * off the end: a small window on a tablet, the outer screen of a flip phone. It has a rail at each side, with the
 * tools behind ⋯ as on a phone on its side.
 */
internal fun tooLowToStack(shape: WindowShape): Boolean =
    shape.widthClass == WindowShape.WidthClass.COMPACT && shape.size.height < StackedRailsHeight

/**
 * The height a rail is placed in, from [top] to [bottom]. [anchored]: its lower end sits on [bottom]; otherwise it
 * is centred, because the window is too short to keep it in the lower part.
 */
internal data class RailBand(
    val top: Dp,
    val bottom: Dp,
    val anchored: Boolean,
) {
    val height: Dp get() = (bottom - top).coerceAtLeast(0.dp)
}

/**
 * The band of the two side rails. Their lower ends sit at about three quarters of the window's height, where the
 * thumbs rest; a lower end any further down is reached by bending the thumb. A window too short to hold [needed]
 * above that line (a phone on its side) centres them in all the height between the system bars instead.
 *
 * @param topLimit the highest a rail may start: the status bar and a margin.
 * @param bottomLimit the lowest a rail may end: the navigation bar and a margin.
 */
internal fun railBand(
    windowHeight: Dp,
    topLimit: Dp,
    bottomLimit: Dp,
    needed: Dp = RailNeededHeight,
): RailBand {
    val end = minOf(windowHeight * RAIL_END, bottomLimit)
    return if (end - topLimit >= needed) {
        RailBand(topLimit, end, anchored = true)
    } else {
        RailBand(topLimit, maxOf(bottomLimit, topLimit), anchored = false)
    }
}

/**
 * The band of the stacked rails of a cover screen: centred, and clear of its rounded corners, which cut into the
 * screen far more than the status bar does.
 */
internal fun coverBand(
    windowHeight: Dp,
    topInset: Dp,
    bottomInset: Dp,
): RailBand {
    val top = maxOf(topInset, CornerClearance)
    return RailBand(top, maxOf(top, windowHeight - maxOf(bottomInset, CornerClearance)), anchored = false)
}

/** Room a rail takes from the side of the window: the cutout or navigation bar there, the margin, itself and a gap. */
internal fun railRoom(inset: Dp): Dp = inset + FloatingBarMargin + RailWidth + RailGap

/**
 * The page above the fold to [pageEnd], the controls below it from [controlsStart], in the tabletop pose, from the
 * window's top. Both keep [SpreadGutter] from the hinge band, as each page of a spread does from a vertical fold.
 */
internal data class TabletopSplit(
    val pageEnd: Dp,
    val controlsStart: Dp,
)

/**
 * Where the reader and the memorization split the window in the tabletop pose ([ReaderChrome.TABLETOP]), `null`
 * outside it. The same line for both, so the page does not move when the memorization starts or ends.
 */
internal fun tabletopSplit(shape: WindowShape): TabletopSplit? {
    val halves = shape.halves?.takeIf { readerChrome(shape) == ReaderChrome.TABLETOP } ?: return null
    val height = shape.size.height
    return TabletopSplit(
        pageEnd = (halves.topEnd - SpreadGutter).coerceIn(0.dp, height),
        controlsStart = (halves.bottomStart + SpreadGutter).coerceIn(0.dp, height),
    )
}

/**
 * Where the controls of a running session (a recitation, the automatic scroll) float: a horizontal row at the foot of
 * the window, between the rails so they never cover each other. With a [seamStart] the row stays in the left half,
 * so no button crosses the fold or the line the two pages meet at.
 *
 * @param seamStart where the left half ends: the start of the fold, or the spine without one; null for one pane.
 * @param low the window is [tooLowToStack]: too narrow for the row between its two rails, which end above it instead.
 * @return the row's span from the window's left edge; the row is centred in it, at most [MaxBarWidth] wide.
 */
internal fun sessionSpan(
    chrome: ReaderChrome,
    windowWidth: Dp,
    seamStart: Dp?,
    leftInset: Dp,
    rightInset: Dp,
    low: Boolean = false,
): ClosedRange<Dp> {
    val left = if (chrome == ReaderChrome.RAILS && !low) railRoom(leftInset) else leftInset + FloatingBarMargin
    val clear = if (low) rightInset + FloatingBarMargin else railRoom(rightInset)
    val right = seamStart?.let { it - FloatingBarMargin } ?: (windowWidth - clear)
    return left..maxOf(left, right)
}

/**
 * Where the left half of a two-pane window ends: the near edge of its fold, or its spine where two pages meet. A phone
 * on its side has a spine too ([WindowShape.spine]), but shows one page across it: the row may cross its middle.
 */
internal fun seamStart(shape: WindowShape): Dp? = spreadSeam(shape)?.start ?: shape.spine?.takeIf { fitsSpread(shape) }

/** The fold two facing pages meet at: a vertical fold that is the window's spine. */
internal fun spreadSeam(shape: WindowShape): ClosedRange<Dp>? =
    shape.panes?.takeIf { it.onFold }?.let { it.leftEnd..it.rightStart }

/**
 * Two facing pages: both [pageWidth] wide, the left one at [leftPage] and the right one, the odd page, at
 * [rightPage], from the window's left edge.
 */
internal data class SpreadLayout(
    val pageWidth: Dp,
    val leftPage: Dp,
    val rightPage: Dp,
)

/**
 * The pages meet at the spine: the middle of the window, or the fold ([seam]) with a gutter on each side, so that
 * no line of text runs over the crease, even when the fold is not at the middle. Each page is as wide as the
 * narrower half allows, and never wider than its height suits. Where the side rails ([railRoom]) can stand beside
 * the pages for a few dp less of page, the pages give them that room; where the pages would shrink more, the rails
 * float over the outer margin of the page, as the toolbar does at its foot.
 *
 * @param margin kept at both outer edges: a notch or a Dynamic Island in landscape ([cutoutSide]).
 */
internal fun spreadLayout(
    width: Dp,
    height: Dp,
    seam: ClosedRange<Dp>?,
    margin: Dp,
    railRoom: Dp = 0.dp,
): SpreadLayout {
    val start = seam?.start ?: (width / 2)
    val end = seam?.endInclusive ?: (width / 2)
    val gutter = if (seam != null) SpreadGutter else 0.dp
    val outer = minOf(start - gutter - margin, width - margin - end - gutter)
    val natural = minOf(outer, height * SPREAD_PAGE_RATIO).coerceAtLeast(0.dp)
    val besideRails = outer - railRoom
    val page = if (natural > besideRails && besideRails >= natural * RAIL_ROOM_SHARE) besideRails else natural
    return SpreadLayout(page, start - gutter - page, end + gutter)
}

/**
 * Two facing pages fit in a tablet or an unfolded phone held sideways, the web app's rule; a phone on its side is too
 * low for a page. They also fit on an open folding phone whose halves each hold a page [MinFoldedPage] wide, though
 * it may be a little taller than wide: each half of the screen is one page of the book.
 */
internal fun fitsSpread(shape: WindowShape): Boolean {
    val width = shape.size.width
    val height = shape.size.height
    val sideways = width > height && width >= SpreadWidth && height >= SpreadHeight
    val seam = spreadSeam(shape)
    return sideways || (seam != null && spreadLayout(width, height, seam, 0.dp).pageWidth >= MinFoldedPage)
}

/**
 * A page is never wider than this share of its height
 * ([PageGeometry.portrait][com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry]); more would push the pair
 * apart.
 */
internal const val SPREAD_PAGE_RATIO = 0.6f

/** The share of its width a page gives up at most so the rails stand beside it rather than over it. */
private const val RAIL_ROOM_SHARE = 0.95f

/** The share of the window's height the side rails end at. */
private const val RAIL_END = 0.74f

private val SpreadWidth = 900.dp
private val SpreadHeight = 600.dp
private val MinFoldedPage = 300.dp

/** Between each page and the fold. */
internal val SpreadGutter = 6.dp

/** A 48 dp button with 4 dp of the rail around it. */
internal val RailWidth = 56.dp

/** Between a rail and what stands beside it. */
internal val RailGap = 4.dp

/**
 * Below this the side rails no longer fit in the lower part of the window: the left rail's page number and four
 * buttons, with room for a slider a finger can still aim along.
 */
private val RailNeededHeight = 390.dp

/** The rounded corners of a cover screen cut this far into its height. */
private val CornerClearance = 60.dp

/** Both rails of a cover screen with a slider a finger can aim along, and their clearance from the corners. */
private val StackedRailsHeight = 580.dp
