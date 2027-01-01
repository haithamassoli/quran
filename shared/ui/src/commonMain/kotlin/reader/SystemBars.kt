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
 * The bars are shown again when the reader leaves the composition, unless another screen still says otherwise
 * ([SystemBarsWishes]).
 */
@Composable
internal expect fun SystemBarsVisibilityEffect(visible: Boolean)

/**
 * What the screens in the composition want of the system's bars. While one screen gives way to the next both are there,
 * and the one that leaves goes last: it must not bring back the bars that the new one has just hidden.
 */
internal class SystemBarsWishes {
    private val wishes = LinkedHashMap<Any, Boolean>()

    /** [screen] wants the bars [visible]; the last to say so is followed. */
    fun say(
        screen: Any,
        visible: Boolean,
    ) {
        wishes.remove(screen)
        wishes[screen] = visible
    }

    /** [screen] is gone. Returns whether the bars are to be seen now. */
    fun leave(screen: Any): Boolean {
        wishes.remove(screen)
        return wishes.values.lastOrNull() ?: true
    }
}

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
 * Where the side safe area follows the system bars ([sideInsetFollowsBars]), the widest margin seen in this window
 * size is kept. On an open iPhone Duo the status bar is a column at the right edge and iOS counts it in the side
 * safe area, which shrinks while [SystemBarsVisibilityEffect] hides the bar: following it would move and resize both
 * facing pages each time the bars show or hide. The cutout's top and bottom are part of what "this window size"
 * means, as a rotation moves the cutout between the top and the sides, so a side inset measured before a rotation is
 * not kept after it.
 *
 * Android's cutout inset is the cutout alone, so it is followed as it is. Keeping the widest there would keep a stale
 * one: after a rotation Android reports the new window size a few frames before the new insets, and the portrait
 * page kept the landscape cutout as its margin, narrower until the next rotation.
 */
internal val cutoutSide: Dp
    @Composable get() {
        val cutout = WindowInsets.displayCutout
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val current = with(density) { maxOf(cutout.getLeft(this, direction), cutout.getRight(this, direction)).toDp() }
        if (!sideInsetFollowsBars) return current
        // A plain holder, not state: the insets it follows already recompose this getter's caller.
        val widest =
            remember(LocalWindowInfo.current.containerSize, cutout.getTop(density), cutout.getBottom(density)) {
                WidestMargin()
            }
        widest.value = maxOf(widest.value, current)
        return widest.value
    }

/**
 * The side inset of [cutoutSide] also counts a status bar that stands at the side, and shrinks while the bar is
 * hidden: iOS on an open iPhone Duo. Android reports the display cutout alone.
 */
internal expect val sideInsetFollowsBars: Boolean

private class WidestMargin {
    var value: Dp = 0.dp
}
