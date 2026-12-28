package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * Where a [ModalSheet] opens: its width, the shift that moves it from the middle of the window to the middle of its
 * pane, and the scrim over the rest.
 */
internal class SheetPlace(
    val modifier: Modifier = Modifier,
    val maxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    val scrim: Color? = null,
)

/**
 * A sheet in the middle of [pane], counted from the left edge of a [window] wide window whatever the layout direction,
 * and never wider than the pane.
 */
internal fun sheetIn(
    pane: ClosedRange<Dp>,
    window: Dp,
    maxWidth: Dp = pane.endInclusive - pane.start,
    scrim: Color? = null,
): SheetPlace =
    SheetPlace(
        // A bottom sheet is centred in the window.
        Modifier.absoluteOffset(x = (pane.start + pane.endInclusive) / 2 - window / 2),
        minOf(maxWidth, pane.endInclusive - pane.start),
        scrim,
    )

/** Over a page that stays in sight beside a pane or a sheet: light enough to read through. */
internal val BesidePageScrim = Color.Black.copy(alpha = 0.16f)
