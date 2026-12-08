package io.github.haithamassoli44.quran.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.uikit.LocalUIViewController
import io.github.haithamassoli44.quran.data.settings.ThemeMode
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
                ThemeMode.LIGHT, ThemeMode.SEPIA -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            }
        viewController.overrideUserInterfaceStyle = style
        // The status bar follows the window, not the embedded Compose view controller.
        viewController.view.window?.overrideUserInterfaceStyle = style
    }
}
