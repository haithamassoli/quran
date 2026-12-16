package com.haithamassoli.aywabayan.ui.designsystem

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpRect
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/**
 * The fold Jetpack WindowManager reports for the activity's window. Its bounds are in window pixels, and the app
 * draws edge to edge from the window's corner, so they convert straight to the root's dp.
 */
@Composable
internal actual fun rememberFold(): Fold? {
    val activity = LocalActivity.current ?: return null
    val density = LocalDensity.current
    val fold by produceState<Fold?>(null, activity, density) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
            val feature = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
            value =
                feature?.let {
                    val bounds = it.bounds
                    with(density) {
                        Fold(
                            bounds =
                                DpRect(
                                    bounds.left.toDp(),
                                    bounds.top.toDp(),
                                    bounds.right.toDp(),
                                    bounds.bottom.toDp(),
                                ),
                            vertical = it.orientation == FoldingFeature.Orientation.VERTICAL,
                            halfOpen = it.state == FoldingFeature.State.HALF_OPENED,
                        )
                    }
                }
        }
    }
    return fold
}
