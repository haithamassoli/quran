package io.github.haithamassoli44.quran.ui

import androidx.compose.ui.window.ComposeUIViewController
import io.github.haithamassoli44.quran.ui.di.initKoin
import platform.UIKit.UIViewController

/** The view controller the SwiftUI app embeds; Swift sees it as `MainViewControllerKt.MainViewController()`. */
@Suppress("ktlint:standard:function-naming")
fun MainViewController(): UIViewController = ComposeUIViewController { App() }

/**
 * Starts dependency injection on iOS. Call it once from the initialiser of the Swift `@main` app; Swift sees
 * it as `MainViewControllerKt.doInitKoin()`.
 */
fun initKoin() {
    initKoin {}
}
