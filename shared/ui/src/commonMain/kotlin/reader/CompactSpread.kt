package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry

// When a phone on its side shows two pages («صفحتان في الوضع الأفقي»), and how each of them is laid out. Wider
// windows have their own rules (ReaderLayout.kt, fitsSpread).

/**
 * Two facing pages in a landscape window too low for [fitsSpread], a phone on its side, when the reader asks for them
 * («صفحتان في الوضع الأفقي»): their lines fill the height and their headers and footers move to the outer margins
 * ([FacingSide]). The window must be wide enough to keep a margin for them beside each page, about 1.6 times its
 * height: every phone held sideways is, a tablet in a split screen may be, a square window is not. A window with a
 * fold has its own rules ([fitsSpread], [tabletop][WindowShape.tabletop]).
 */
internal fun fitsCompactSpread(shape: WindowShape): Boolean {
    val width = shape.size.width
    val height = shape.size.height
    return shape.fold == null && width >= height * COMPACT_SPREAD_RATIO && !fitsSpread(shape)
}

/**
 * Whether «صفحتان في الوضع الأفقي» means anything on this device: its window, or the same window turned on its side,
 * fits [fitsCompactSpread]. Settings is often opened with the phone upright, and still offers it there; a tablet,
 * whose pages face each other by themselves, does not.
 */
internal fun offersCompactSpread(shape: WindowShape): Boolean =
    fitsCompactSpread(shape) ||
        fitsCompactSpread(WindowShape(DpSize(shape.size.height, shape.size.width), shape.fold))

/**
 * Which of two facing pages on a phone on its side a page is, and what it keeps clear of: [gutter] from the spine,
 * [outerMargin] from the window's edge (a notch or a Dynamic Island, [cutoutSide]). Its lines are drawn so small
 * that their masks may be decoded [maskSample] times smaller ([PageGeometry.lineMaskSample]).
 */
@Immutable
internal data class FacingSide(
    val isRight: Boolean,
    val gutter: Dp,
    val outerMargin: Dp,
    val maskSample: Int = 1,
)

/** Each page takes about 0.6 of the height and keeps a third of that for its labels beside it. */
private const val COMPACT_SPREAD_RATIO = 1.6f

/** Between each facing page on a phone and the spine: no fold, a hairline of paper. */
internal val CompactSpreadGutter = 4.dp
