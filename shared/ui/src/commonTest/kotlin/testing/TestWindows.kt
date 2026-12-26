package com.haithamassoli.aywabayan.ui.testing

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape

/** A window of [width] by [height] dp (points on iOS), with a [fold] when the device has one. */
internal fun window(
    width: Int,
    height: Int,
    fold: Fold? = null,
) = WindowShape(DpSize(width.dp, height.dp), fold)

/** A fold from the top of a window to its foot, [at] dp from the left, [hinge] dp wide on a device with one. */
internal fun verticalFold(
    at: Int,
    height: Int,
    halfOpen: Boolean = false,
    hinge: Int = 0,
) = Fold(DpRect(at.dp, 0.dp, (at + hinge).dp, height.dp), vertical = true, halfOpen = halfOpen)

/** A fold across a window, [at] dp from the top, [hinge] dp high on a device with one. */
internal fun horizontalFold(
    at: Int,
    width: Int,
    halfOpen: Boolean = true,
    hinge: Int = 0,
) = Fold(DpRect(0.dp, at.dp, width.dp, (at + hinge).dp), vertical = false, halfOpen = halfOpen)
