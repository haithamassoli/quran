package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shows or hides the status and navigation bars together with the reader's own bars, so the page is read
 * full screen (Ayah's `systemUiHelper`). Hidden bars come back transiently with a swipe from the edge.
 * The bars are shown again when the reader leaves the composition.
 */
@Composable
internal expect fun SystemBarsVisibilityEffect(visible: Boolean)

/**
 * The status bar inset, kept while [SystemBarsVisibilityEffect] hides the bar, so the reader's top bar keeps
 * its height while both slide away together.
 */
internal expect val WindowInsets.Companion.stableStatusBars: WindowInsets
    @Composable get

/** The navigation bar inset, kept while the bar is hidden; see [stableStatusBars]. */
internal expect val WindowInsets.Companion.stableNavigationBars: WindowInsets
    @Composable get

@Composable
internal expect fun KeepScreenAwake()

/**
 * The status bar can stand over the right edge of a cover screen, where its rails are: the iPhone Duo's cover puts
 * it in a column at the top right, over the content, and the safe area does not report it. Android keeps the status
 * bar at the top, above the rails.
 */
internal expect val statusBarOverCoverRails: Boolean

/**
 * How far the page keeps from the left and the right edge: the width of a notch or a Dynamic Island on its side, in
 * landscape, where the page is nearly as wide as the screen and would run its lines under it. Zero in portrait,
 * where the cutout is at the top. Only the side that has the cutout reports it, so both sides take it and the page
 * stays centred.
 *
 * The pages keep this margin inside the pager rather than around it, so a swipe that starts there still turns the
 * page.
 *
 * The widest margin seen in this window size is kept. On an open iPhone Duo the status bar is a column at the
 * right edge and iOS counts it in the side safe area, which shrinks while [SystemBarsVisibilityEffect] hides the
 * bar: following it would move and resize both facing pages each time the bars show or hide.
 */
internal val cutoutSide: Dp
    @Composable get() {
        val cutout = WindowInsets.displayCutout
        val direction = LocalLayoutDirection.current
        val current =
            with(LocalDensity.current) {
                maxOf(cutout.getLeft(this, direction), cutout.getRight(this, direction)).toDp()
            }
        // A plain holder, not state: the insets it follows already recompose this getter's caller.
        val widest = remember(LocalWindowInfo.current.containerSize) { WidestMargin() }
        widest.value = maxOf(widest.value, current)
        return widest.value
    }

private class WidestMargin {
    var value: Dp = 0.dp
}
