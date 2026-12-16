package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.haithamassoli.aywabayan.ui.designsystem.safeSides

/**
 * Carries [SystemBarsVisibilityEffect] to the iOS app shell. UIKit hides the status bar and the home indicator
 * only for the root view controller (`prefersStatusBarHidden`, `prefersHomeIndicatorAutoHidden`), and the root
 * is SwiftUI's hosting controller, which does not ask the Compose view controller embedded in it. So the effect
 * reports the visibility it wants and the shell applies it to its SwiftUI view.
 *
 * It also keeps [stableStatusBars] and [stableNavigationBars] stable. Without a notch or a Dynamic Island the
 * top of the safe area is the status bar itself: it drops to zero while the bar is hidden and grows back only
 * after the bar is shown again, which would make the reader's top bar jump in height while it slides. So the
 * insets seen with the bars shown are held from the moment they are hidden until the safe area has grown back
 * to them. With a Dynamic Island the safe area keeps its height (62 pt at the top on an iPhone 18 Pro, shown or
 * hidden) and holding it changes nothing.
 *
 * [screenSides] are held the same way, on their own, so that sides which come back otherwise than they left never
 * keep the bars' insets held. On the iPhone Duo's inner screen the status bar sits in the top right corner and the
 * safe area keeps 84 pt at the right only while it shows; on its cover screen the sensor housing keeps the same
 * 84 pt whether the bar shows or not.
 *
 * @param onVisibilityChange called on the main thread with `false` when the reader goes full screen and `true`
 *   when it comes back or leaves the composition, only when the visibility changes.
 * @param verticalBar where the shell reports the iPhone Duo's vertical bar ([systemVerticalBar]).
 */
internal class SystemBarsHost(
    private val onVisibilityChange: (Boolean) -> Unit,
    val verticalBar: VerticalBarHost,
) {
    private var visible by mutableStateOf(true)
    private var holding by mutableStateOf(false)
    private var holdingSides by mutableStateOf(false)
    private var shownStatusBars by mutableStateOf(WindowInsets(0, 0, 0, 0))
    private var shownNavigationBars by mutableStateOf(WindowInsets(0, 0, 0, 0))
    private var shownSides by mutableStateOf(WindowInsets(0, 0, 0, 0))
    private var windowSize: IntSize? = null

    /** The status bar insets to keep at least, while the bars are hidden or coming back. */
    val heldStatusBars: WindowInsets? get() = if (holding) shownStatusBars else null

    /** The home indicator insets to keep at least; see [heldStatusBars]. */
    val heldNavigationBars: WindowInsets? get() = if (holding) shownNavigationBars else null

    /** The side insets to keep at least; see [heldStatusBars]. */
    val heldSides: WindowInsets? get() = if (holdingSides) shownSides else null

    fun setVisible(visible: Boolean) {
        if (visible == this.visible) return
        this.visible = visible
        if (!visible) {
            holding = true
            holdingSides = true
        }
        onVisibilityChange(visible)
    }

    /**
     * Provides this host to [content]. The insets are followed here, beside the whole app, rather than by the
     * reader's bars, which leave the composition while hidden: the reader may open full screen, before its top
     * bar has ever seen the status bar.
     */
    @Composable
    fun Provide(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalSystemBarsHost provides this) {
            FollowInsets()
            content()
        }
    }

    @Composable
    private fun FollowInsets() {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val windowSize = LocalWindowInfo.current.containerSize
        val statusBars = WindowInsets.statusBars.frozen(density, layoutDirection)
        val navigationBars = WindowInsets.navigationBars.frozen(density, layoutDirection)
        val sides = WindowInsets.safeSides.frozen(density, layoutDirection)
        val visible = visible
        SideEffect {
            // A rotation or a resize changes the insets for good, over several frames, so the held ones no longer
            // apply. Rotated while hidden, the bars then come back with whatever the safe area is at that moment.
            if (windowSize != this.windowSize) {
                this.windowSize = windowSize
                holding = false
                holdingSides = false
            }
            if (holding && visible && statusBars.covers(shownStatusBars, density, layoutDirection) &&
                navigationBars.covers(shownNavigationBars, density, layoutDirection)
            ) {
                holding = false
            }
            if (holdingSides && visible && sides.covers(shownSides, density, layoutDirection)) holdingSides = false
            if (!holding) {
                shownStatusBars = statusBars
                shownNavigationBars = navigationBars
            }
            if (!holdingSides) shownSides = sides
        }
    }
}

/** The current values of these insets, which then no longer follow the safe area. */
private fun WindowInsets.frozen(
    density: Density,
    layoutDirection: LayoutDirection,
): WindowInsets =
    WindowInsets(
        left = getLeft(density, layoutDirection),
        top = getTop(density),
        right = getRight(density, layoutDirection),
        bottom = getBottom(density),
    )

private fun WindowInsets.covers(
    other: WindowInsets,
    density: Density,
    layoutDirection: LayoutDirection,
): Boolean =
    getLeft(density, layoutDirection) >= other.getLeft(density, layoutDirection) &&
        getTop(density) >= other.getTop(density) &&
        getRight(density, layoutDirection) >= other.getRight(density, layoutDirection) &&
        getBottom(density) >= other.getBottom(density)

/**
 * The [SystemBarsHost] of the Compose view controller, provided by `MainViewController`; `null` where nothing
 * hosts the system bars (tests), and then the reader leaves them alone.
 */
internal val LocalSystemBarsHost: ProvidableCompositionLocal<SystemBarsHost?> = staticCompositionLocalOf { null }

@Composable
internal actual fun SystemBarsVisibilityEffect(visible: Boolean) {
    val host = LocalSystemBarsHost.current ?: return
    DisposableEffect(host) {
        onDispose { host.setVisible(true) }
    }
    LaunchedEffect(host, visible) { host.setVisible(visible) }
}

internal actual val WindowInsets.Companion.stableStatusBars: WindowInsets
    @Composable get() {
        val insets = WindowInsets.statusBars
        return LocalSystemBarsHost.current?.heldStatusBars?.let(insets::union) ?: insets
    }

internal actual val WindowInsets.Companion.stableNavigationBars: WindowInsets
    @Composable get() {
        val insets = WindowInsets.navigationBars
        return LocalSystemBarsHost.current?.heldNavigationBars?.let(insets::union) ?: insets
    }

internal actual val systemVerticalBar: VerticalBar?
    @Composable get() = LocalSystemBarsHost.current?.verticalBar?.bar

internal actual val WindowInsets.Companion.screenSides: WindowInsets
    @Composable get() {
        val insets = WindowInsets.safeSides
        return LocalSystemBarsHost.current?.heldSides?.let(insets::union) ?: insets
    }

@Composable
internal actual fun KeepScreenAwake() {
    DisposableEffect(Unit) {
        val app = platform.UIKit.UIApplication.sharedApplication
        val previous = app.idleTimerDisabled
        app.idleTimerDisabled = true
        onDispose { app.idleTimerDisabled = previous }
    }
}
