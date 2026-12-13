package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable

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
