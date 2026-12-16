package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.LayoutDirection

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
 * The parts of the left and the right edge that the hardware covers: a notch or a Dynamic Island in landscape, or
 * the sensor housing that runs down the right edge of the iPhone Duo's cover screen in portrait, where the status
 * bar sits beside the content rather than above it. Like [stableStatusBars], it keeps its value while the reader
 * hides the system bars, so neither the page nor the bars move when they come and go.
 *
 * Only these sides, never the top or the bottom: the bars add [stableStatusBars] and [stableNavigationBars] for
 * those.
 */
internal expect val WindowInsets.Companion.screenSides: WindowInsets
    @Composable get

/**
 * How far the page keeps from the left and the right edge ([screenSides]), so that its lines never run under a
 * notch, a Dynamic Island or a sensor housing.
 *
 * In a landscape window both sides take the wider of the two, so the page stays centred: it is nearly as wide as
 * the screen there, and a pair of facing pages keeps its spine on the middle of the screen, on the fold of an
 * unfolded phone. In a portrait window the page is as wide as the window allows, so each side keeps only its own
 * inset: doubling the 84 pt housing of the iPhone Duo's cover screen would take away a fifth of the page's width.
 *
 * The pages keep these margins inside the pager rather than around it, so a swipe that starts there still turns
 * the page.
 */
internal val pageSides: PaddingValues
    @Composable get() {
        val sides = WindowInsets.screenSides
        val window = LocalWindowInfo.current.containerDpSize
        return with(LocalDensity.current) {
            val left = sides.getLeft(this, LayoutDirection.Ltr).toDp()
            val right = sides.getRight(this, LayoutDirection.Ltr).toDp()
            if (window.height > window.width) {
                PaddingValues.Absolute(left = left, right = right)
            } else {
                val side = maxOf(left, right)
                PaddingValues.Absolute(left = side, right = side)
            }
        }
    }
