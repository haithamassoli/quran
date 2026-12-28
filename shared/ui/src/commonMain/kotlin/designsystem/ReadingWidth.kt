package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times

/**
 * The widest a column of text or a list of rows grows. Across a tablet a line would hold twice the words an eye
 * follows back to the start of the next one, and a row's button would stand a hand away from its title.
 */
internal val ReadingWidth = 640.dp

/**
 * What is left at each side of a column at most [widest] in the middle of [width]. It goes into the padding of a
 * list's content rather than around the list, which keeps filling the screen: a finger scrolls it from the margins too.
 */
internal fun sideRoom(
    width: Dp,
    widest: Dp = ReadingWidth,
): Dp = ((width - widest) / 2).coerceAtLeast(0.dp)

/** [sideRoom] of a screen that fills the window. */
@Composable
internal fun sideRoom(): Dp = sideRoom(LocalWindowShape.current.size.width)

/**
 * How much larger the text mushaf and the tafsir mode are than on a phone, before the size the reader pinched: a
 * tablet is read from farther away. By the shorter side, so that turning it on its side keeps the size.
 */
internal fun textBase(shape: WindowShape): Float =
    if (minOf(shape.size.width, shape.size.height) >= TabletSide) TABLET_TEXT else 1f

/** Between an open folding phone, held as near as a phone, and the smallest iPad (744 dp). */
private val TabletSide = 700.dp

private const val TABLET_TEXT = 1.15f

/**
 * This padding, or more at the sides where a [width] wide pane would make the lines longer than they read well: as
 * many words as [ReadingWidth] holds in the text's own size, so larger text gets a wider column and keeps its lines.
 */
@Composable
internal fun PaddingValues.roundColumn(
    width: Dp,
    zoom: TextZoom,
): PaddingValues {
    val base = textBase(LocalWindowShape.current)
    val left = calculateLeftPadding(LayoutDirection.Ltr)
    val right = calculateRightPadding(LayoutDirection.Ltr)
    // Derived: a step of the size composes the pages again only where it moves the sides, which a phone's never do.
    val side by remember(width, zoom, base) { derivedStateOf { columnSide(width, zoom.scale * base) } }
    SideEffect {
        zoom.widthAt = { scale ->
            val room = columnSide(width, scale * base)
            (width - maxOf(left, room) - maxOf(right, room)).value.coerceAtLeast(1f)
        }
    }
    return PaddingValues.Absolute(
        left = maxOf(left, side),
        top = calculateTopPadding(),
        right = maxOf(right, side),
        bottom = calculateBottomPadding(),
    )
}

/** [sideRoom] of a column of text [scale] times its normal size, which never makes it narrower. */
private fun columnSide(
    width: Dp,
    scale: Float,
): Dp = sideRoom(width, ReadingWidth * scale.coerceAtLeast(1f))
