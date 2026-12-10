package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import com.haithamassoli.aywabayan.data.settings.ThemeMode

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

/** Entry point for the Ayah-specific tokens: `AyWaBayanThemeTokens.colors.quranText`. */
object AyWaBayanThemeTokens {
    val colors: AyahColors
        @Composable @ReadOnlyComposable
        get() = LocalAyahColors.current
}

@Composable
fun AyWaBayanTheme(
    themeMode: ThemeMode,
    blackBackground: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark(isSystemInDarkTheme())
    val layoutDirection = LocalLayoutDirection.current
    val typography = remember(layoutDirection) { Typography().withContentDirection(layoutDirection) }
    CompositionLocalProvider(LocalAyahColors provides ayahColors(dark, blackBackground)) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = typography,
            content = content,
        )
    }
}

/**
 * [this] typography with every style taking its paragraph direction from its own text, while staying on the side
 * the [layoutDirection] starts from.
 *
 * The app is laid out right to left (see `App`), and a style without a text direction turns that layout direction
 * into a forced right-to-left paragraph (`TextDirection.Rtl`, on Android as on iOS). Latin text, such as a bookmark
 * name typed in English or a file path, then gets its full stop or ellipsis at the wrong end. Taking the direction
 * from the first strong character (the layout direction when there is none) is what UIKit and Android views do,
 * and keeps Arabic text, which starts with an Arabic letter, right to left.
 *
 * `TextAlign.Start` follows the paragraph direction, so that alone would also move Latin text to the left edge
 * of full-width rows. Aligning to the side of the layout instead keeps every text where it was, as UIKit's natural
 * alignment and Android's view gravity do. MaterialTheme provides [Typography.bodyLarge] as `LocalTextStyle`, so
 * plain `Text`s get these defaults too; a text that sets its own style or alignment keeps it.
 */
internal fun Typography.withContentDirection(layoutDirection: LayoutDirection): Typography {
    val paragraph =
        TextStyle(
            textDirection = TextDirection.Content,
            textAlign = if (layoutDirection == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left,
        )
    return copy(
        displayLarge = displayLarge.merge(paragraph),
        displayMedium = displayMedium.merge(paragraph),
        displaySmall = displaySmall.merge(paragraph),
        headlineLarge = headlineLarge.merge(paragraph),
        headlineMedium = headlineMedium.merge(paragraph),
        headlineSmall = headlineSmall.merge(paragraph),
        titleLarge = titleLarge.merge(paragraph),
        titleMedium = titleMedium.merge(paragraph),
        titleSmall = titleSmall.merge(paragraph),
        bodyLarge = bodyLarge.merge(paragraph),
        bodyMedium = bodyMedium.merge(paragraph),
        bodySmall = bodySmall.merge(paragraph),
        labelLarge = labelLarge.merge(paragraph),
        labelMedium = labelMedium.merge(paragraph),
        labelSmall = labelSmall.merge(paragraph),
    )
}
