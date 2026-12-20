package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape

/**
 * The body of a sheet in two parts: one above the other in a single scrolling column, or, on a phone on its side
 * ([com.haithamassoli.aywabayan.ui.designsystem.WindowShape.sideways]), side by side, each scrolling on its own. A
 * sheet as tall as the window still leaves a phone on its side about 300 dp for its body; stacked, what a reader
 * opens the sheet for lies below the fold, where nothing says it is there. [first] stands at the right, where the
 * reading starts.
 *
 * @param gap between the sections of a part, and between the two parts one above the other.
 * @param columnGap between the two parts side by side; none for cards that keep their own margins
 *   ([GroupedCard]).
 * @param modifier the whole body, around the row or the scrolling column.
 * @param columnPadding inside each scroll, around its part: the room a part keeps from the sheet's edges.
 *
 * Turning the phone moves the parts between the two layouts without recreating them, so what they remember (a
 * search typed in the reciters, a choice half made) survives; the first part's scroll position carries over too.
 */
@Composable
internal fun SheetColumns(
    gap: Dp,
    first: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    columnPadding: PaddingValues = PaddingValues(),
    columnGap: Dp = gap,
    second: @Composable ColumnScope.() -> Unit,
) {
    val currentFirst by rememberUpdatedState(first)
    val currentSecond by rememberUpdatedState(second)
    val firstPart = remember { movableContentWithReceiverOf<ColumnScope> { currentFirst() } }
    val secondPart = remember { movableContentWithReceiverOf<ColumnScope> { currentSecond() } }
    val firstScroll = rememberScrollState()
    val secondScroll = rememberScrollState()
    // One root for [modifier] in both layouts.
    Box(modifier) {
        if (LocalWindowShape.current.sideways) {
            Row(horizontalArrangement = Arrangement.spacedBy(columnGap), verticalAlignment = Alignment.Top) {
                Column(
                    Modifier.weight(1f).verticalScroll(firstScroll).padding(columnPadding),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) { firstPart() }
                Column(
                    Modifier.weight(1f).verticalScroll(secondScroll).padding(columnPadding),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) { secondPart() }
            }
        } else {
            Column(
                Modifier.verticalScroll(firstScroll).padding(columnPadding),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                firstPart()
                secondPart()
            }
        }
    }
}

/**
 * The room around a sheet's body inside its scroll: [vertical] above and below, and the navigation bar's, under the
 * body or, with buttons on a phone on its side, beside it. For [SheetColumns]' parts, each in a scroll of its own.
 */
@Composable
internal fun sheetBodyPadding(vertical: Dp = 16.dp): PaddingValues {
    val bars = WindowInsets.navigationBars.asPaddingValues()
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = bars.calculateStartPadding(direction),
        top = vertical + bars.calculateTopPadding(),
        end = bars.calculateEndPadding(direction),
        bottom = vertical + bars.calculateBottomPadding(),
    )
}

/**
 * A sheet's drag handle: Material's, or none on a phone on its side, where its 48 dp are a seventh of the height
 * and every such sheet has a button that closes it in its header. The sheet still follows a swipe down.
 */
internal val sheetDragHandle: (@Composable () -> Unit)?
    @Composable get() = if (LocalWindowShape.current.sideways) null else ({ BottomSheetDefaults.DragHandle() })
