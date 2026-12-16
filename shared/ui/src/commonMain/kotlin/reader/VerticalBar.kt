package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp

/**
 * Where the system places an app's bars beside its content rather than above it: the vertical bar of the iPhone
 * Duo (iOS 27.1 and later), the strip at the right edge under the status bar that a standard toolbar moves into.
 * The status bar runs down that edge there, so a horizontal bar at the top would only lose the room the strip
 * already keeps; the reader's top bar stands in the strip instead ([ReaderTopBar]).
 *
 * Measured in the window, which the reader fills: [left] and [width] across, from [top], the first point under the
 * status bar, down to [bottom].
 */
@Immutable
internal data class VerticalBar(
    val left: Dp,
    val top: Dp,
    val width: Dp,
    val bottom: Dp,
)

/** The [VerticalBar] of this window; `null` where the system keeps every bar horizontal, as on Android. */
internal expect val systemVerticalBar: VerticalBar?
    @Composable get
