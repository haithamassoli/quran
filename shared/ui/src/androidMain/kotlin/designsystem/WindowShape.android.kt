package com.haithamassoli.aywabayan.ui.designsystem

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntSize
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/**
 * The fold Jetpack WindowManager reports for the activity's window. Its bounds are in window pixels, and the app
 * draws edge to edge from the window's corner, so they convert straight to the root's dp.
 *
 * WindowManager reports a frame or more after the first composition, and folding or unfolding recreates the
 * activity. Until it reports, the fold last seen for a window of this size stands in for it ([LastFold]), so an
 * unfolded reader opens on its facing pages instead of one page that becomes two.
 */
@Composable
internal actual fun rememberFold(): Fold? {
    val activity = LocalActivity.current ?: return null
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val fold by produceState(LastFold.forWindow(window), activity, density, window) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
            val feature = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
            val reported = feature?.let { density.toFold(it) }
            LastFold.remember(window, reported)
            value = reported
        }
    }
    return fold
}

private fun Density.toFold(feature: FoldingFeature): Fold {
    val bounds = feature.bounds
    return Fold(
        bounds = DpRect(bounds.left.toDp(), bounds.top.toDp(), bounds.right.toDp(), bounds.bottom.toDp()),
        vertical = feature.orientation == FoldingFeature.Orientation.VERTICAL,
        halfOpen = feature.state == FoldingFeature.State.HALF_OPENED,
    )
}

/** The last fold reported in this process, with the size of the window it was reported for; read on the main thread. */
private object LastFold {
    private var window: IntSize? = null
    private var fold: Fold? = null

    fun forWindow(size: IntSize): Fold? = fold.takeIf { size == window }

    fun remember(
        size: IntSize,
        reported: Fold?,
    ) {
        window = size
        fold = reported
    }
}
