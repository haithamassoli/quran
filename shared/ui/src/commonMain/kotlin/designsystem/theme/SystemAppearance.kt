package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.data.settings.ThemeMode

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
