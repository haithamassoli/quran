package io.github.haithamassoli44.quran.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import io.github.haithamassoli44.quran.data.settings.ThemeMode

/** Whether [this] mode results in a dark colour scheme, given the light/dark setting of the system. */
fun ThemeMode.isDark(isSystemDark: Boolean): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT, ThemeMode.SEPIA -> false
    }

internal fun ThemeMode.colorScheme(isSystemDark: Boolean): ColorScheme =
    when (this) {
        ThemeMode.SYSTEM -> if (isSystemDark) DarkColors else LightColors
        ThemeMode.LIGHT -> LightColors
        ThemeMode.DARK -> DarkColors
        ThemeMode.SEPIA -> SepiaColors
    }

@Composable
fun QuranTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = themeMode.colorScheme(isSystemInDarkTheme()),
        content = content,
    )
}
