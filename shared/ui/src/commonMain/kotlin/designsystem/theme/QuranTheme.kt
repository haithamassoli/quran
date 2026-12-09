package io.github.haithamassoli44.quran.ui.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import io.github.haithamassoli44.quran.data.settings.ThemeMode

/** Whether [this] mode results in a dark colour scheme, given the light/dark setting of the system. */
fun ThemeMode.isDark(isSystemDark: Boolean): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

internal fun ayahColors(
    dark: Boolean,
    blackBackground: Boolean,
): AyahColors =
    when {
        !dark -> LightAyahColors
        blackBackground -> BlackAyahColors
        else -> DarkAyahColors
    }

/** Entry point for the Ayah-specific tokens: `QuranThemeTokens.colors.quranText`. */
object QuranThemeTokens {
    val colors: AyahColors
        @Composable @ReadOnlyComposable
        get() = LocalAyahColors.current
}

@Composable
fun QuranTheme(
    themeMode: ThemeMode,
    blackBackground: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark(isSystemInDarkTheme())
    CompositionLocalProvider(LocalAyahColors provides ayahColors(dark, blackBackground)) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            content = content,
        )
    }
}
