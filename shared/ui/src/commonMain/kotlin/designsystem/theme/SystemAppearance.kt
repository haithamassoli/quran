package io.github.haithamassoli44.quran.ui.designsystem.theme

import androidx.compose.runtime.Composable
import io.github.haithamassoli44.quran.data.settings.ThemeMode

/**
 * Keeps the system chrome around the app (status bar and navigation bar icons) readable on top of the
 * theme picked inside the app, which can differ from the light/dark setting of the system.
 *
 * @param isDark whether [themeMode] currently resolves to a dark colour scheme.
 */
@Composable
internal expect fun SystemAppearanceEffect(
    themeMode: ThemeMode,
    isDark: Boolean,
)
