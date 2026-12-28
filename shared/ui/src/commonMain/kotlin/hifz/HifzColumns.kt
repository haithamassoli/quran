package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape

/**
 * How two columns share a [WindowShape.wide] window: the [first] at the right, the [second] at the left, and the [gap]
 * between them. Equal ones, no wider than is good to read, unless the window folds between them: then each stays on its
 * side of the fold, or of the hinge when it is a band.
 *
 * @property width of both and what is beside them, up to the insets of the window.
 */
internal data class HifzColumns(
    val first: Float = 1f,
    val second: Float = 1f,
    val gap: Dp = ColumnGap,
    val width: Dp = 1120.dp,
)

/** @param left where the second column begins, from the left edge of the window; [right], the first from the right one. */
internal fun hifzColumns(
    shape: WindowShape,
    left: Dp,
    right: Dp,
): HifzColumns {
    val panes = shape.panes?.takeIf { it.onFold } ?: return HifzColumns()
    val first = shape.size.width - right - panes.rightStart - ColumnGap / 2
    val second = panes.leftEnd - ColumnGap / 2 - left
    return HifzColumns(
        // A row refuses a share of nothing, which a sliver of a window beside the fold would come to.
        first.value.coerceAtLeast(1f),
        second.value.coerceAtLeast(1f),
        gap = panes.rightStart - panes.leftEnd + ColumnGap,
        width = Dp.Unspecified,
    )
}

@Composable
internal fun hifzColumns(): HifzColumns {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    return hifzColumns(
        LocalWindowShape.current,
        left = insets.calculateLeftPadding(direction) + ColumnEdge,
        right = insets.calculateRightPadding(direction) + ColumnEdge,
    )
}

/** Between the content of a screen of «حفظي» and the insets of the window. */
internal val ColumnEdge = 16.dp

private val ColumnGap = 20.dp
