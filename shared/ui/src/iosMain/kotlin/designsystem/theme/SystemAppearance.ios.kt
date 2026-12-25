package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import platform.UIKit.UIScreen
import platform.UIKit.UIUserInterfaceStyle

@Composable
internal actual fun SystemAppearanceEffect(
    themeMode: ThemeMode,
    isDark: Boolean,
) {
    val viewController = LocalUIViewController.current
    LaunchedEffect(viewController, themeMode) {
        // An explicit light or dark theme overrides the interface style, so UIKit draws the status bar (and
        // the keyboard, menus, ...) to match it; `SYSTEM` hands control back to the system setting.
        val style =
            when (themeMode) {
                ThemeMode.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
                ThemeMode.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
                ThemeMode.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            }
        viewController.overrideUserInterfaceStyle = style
        // The status bar follows the window, not the embedded Compose view controller.
        viewController.view.window?.overrideUserInterfaceStyle = style
    }
}

/** Asked of the screen: the app's own views answer with the style that [SystemAppearanceEffect] set on them. */
@Composable
internal actual fun isPhoneDark(): Boolean {
    var dark by remember { mutableStateOf(screenIsDark()) }
    // The phone changes it in Settings or the Control Centre, and the app resumes from both.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { dark = screenIsDark() }
    return dark
}

private fun screenIsDark() =
    UIScreen.mainScreen.traitCollection.userInterfaceStyle == UIUserInterfaceStyle.UIUserInterfaceStyleDark
