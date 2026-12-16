package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp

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
 * How far the page keeps from the left and the right edge: the width of a notch or a Dynamic Island on its side, in
 * landscape, where the page is nearly as wide as the screen and would run its lines under it. Zero in portrait,
 * where the cutout is at the top. Only the side that has the cutout reports it, so both sides take it and the page
 * stays centred.
 *
 * The pages keep this margin inside the pager rather than around it, so a swipe that starts there still turns the
 * page.
 */
internal val cutoutSide: Dp
    @Composable get() {
        val cutout = WindowInsets.displayCutout
        val direction = LocalLayoutDirection.current
        return with(LocalDensity.current) {
            maxOf(cutout.getLeft(this, direction), cutout.getRight(this, direction)).toDp()
        }
    }
