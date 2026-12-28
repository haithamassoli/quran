package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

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
