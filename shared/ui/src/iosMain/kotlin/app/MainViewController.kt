package io.github.haithamassoli44.quran.ui.app

import androidx.compose.ui.window.ComposeUIViewController
import io.github.haithamassoli44.quran.ui.reader.SystemBarsHost
import platform.UIKit.UIViewController

/**
 * The view controller the SwiftUI app embeds; Swift sees it as
 * `MainViewControllerKt.MainViewController(onSystemBarsVisibilityChange:)`.
 *
 * @param onSystemBarsVisibilityChange called with `false` when the reader goes full screen and `true` when it
 *   comes back. Only the root view controller hides the status bar and the home indicator, and that is SwiftUI's,
 *   so the app applies the visibility there (`.statusBarHidden`, `.persistentSystemOverlays`).
 */
@Suppress("ktlint:standard:function-naming")
fun MainViewController(onSystemBarsVisibilityChange: (Boolean) -> Unit): UIViewController {
    val systemBars = SystemBarsHost(onSystemBarsVisibilityChange)
    return ComposeUIViewController { systemBars.Provide { App() } }
}

/**
 * Starts dependency injection on iOS. Call it once from the initialiser of the Swift `@main` app; Swift sees
 * it as `MainViewControllerKt.doInitKoin()`.
 */
fun initKoin() {
    initKoin {}
}
