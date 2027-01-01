package com.haithamassoli.aywabayan.ui.reader

import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.WeakHashMap

@Composable
internal actual fun SystemBarsVisibilityEffect(visible: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    val wishes = remember(window) { WishesOfWindows.getOrPut(window) { SystemBarsWishes() } }
    val screen = remember { Any() }
    DisposableEffect(controller) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose { controller.setBarsVisible(wishes.leave(screen)) }
    }
    LaunchedEffect(controller, visible) {
        wishes.say(screen, visible)
        controller.setBarsVisible(visible)
    }
}

/** By window, which a screen shares with the one it gives way to. */
private val WishesOfWindows = WeakHashMap<Window, SystemBarsWishes>()

private fun WindowInsetsControllerCompat.setBarsVisible(visible: Boolean) {
    if (visible) show(WindowInsetsCompat.Type.systemBars()) else hide(WindowInsetsCompat.Type.systemBars())
}

@OptIn(ExperimentalLayoutApi::class)
internal actual val WindowInsets.Companion.stableStatusBars: WindowInsets
    // On a desktop the window's caption bar stands where a tablet has its status bar, and stays while the bars hide.
    @Composable get() = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.captionBar)

@OptIn(ExperimentalLayoutApi::class)
internal actual val WindowInsets.Companion.stableNavigationBars: WindowInsets
    @Composable get() = WindowInsets.navigationBarsIgnoringVisibility

@Composable
internal actual fun KeepScreenAwake() {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
}

internal actual val statusBarOverCoverRails: Boolean = false

internal actual val sideInsetFollowsBars: Boolean = false
