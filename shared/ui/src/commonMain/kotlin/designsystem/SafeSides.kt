package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * The left and the right of the safe area: a notch or a Dynamic Island on a phone held sideways, a navigation bar at
 * a side, and the sensor housing that runs down the right edge of the iPhone Duo's cover screen, beside which its
 * status bar stands. Backgrounds run to the edges; buttons and text keep inside these.
 *
 * On iOS, Compose reports that housing only in `safeDrawing`: its `statusBars` and `displayCutout` keep to the top
 * there, so padding for them alone leaves a row's last button under the status bar.
 */
internal val WindowInsets.Companion.safeSides: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

/**
 * The insets of a modal bottom sheet's content: Material's, which keep to the top and the bottom, and the part of
 * [safeSides] that the sheet reaches. Material centres a sheet of at most [BottomSheetDefaults.SheetMaxWidth], so
 * on a wide window it stays clear of a notch by itself, and only a narrow one, such as the iPhone Duo's cover
 * screen, runs the sheet under the sensor housing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun sheetWindowInsets(): WindowInsets {
    val sides = WindowInsets.safeSides
    val window = LocalWindowInfo.current.containerDpSize
    val margin = ((window.width - BottomSheetDefaults.SheetMaxWidth) / 2).coerceAtLeast(0.dp)
    val reached =
        with(LocalDensity.current) {
            WindowInsets(
                left = (sides.getLeft(this, LayoutDirection.Ltr).toDp() - margin).coerceAtLeast(0.dp),
                right = (sides.getRight(this, LayoutDirection.Ltr).toDp() - margin).coerceAtLeast(0.dp),
            )
        }
    return BottomSheetDefaults.modalWindowInsets.union(reached)
}

/**
 * A Scaffold's padding for content that scrolls under the bottom inset: the top bar's height and the Scaffold's
 * sides (on iOS the safe area's, the iPhone Duo's sensor housing included), with [bottom] in place of the Scaffold's
 * own bottom.
 */
@Composable
internal fun PaddingValues.aboveContent(bottom: Dp = 0.dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
        bottom = bottom,
    )
}
