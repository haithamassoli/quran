package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.ThemeMode

/** Whether [this] mode results in a dark colour scheme, given the light/dark setting of the system. */
fun ThemeMode.isDark(isSystemDark: Boolean): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

/**
 * The colours of the page: [whiteBackground] and [creamBackground] apply in the light theme only, white before cream,
 * and [blackBackground] in the dark one.
 */
internal fun ayahColors(
    dark: Boolean,
    blackBackground: Boolean = false,
    whiteBackground: Boolean = false,
    ornaments: OrnamentStyle = OrnamentStyle.CLASSIC,
    creamBackground: Boolean = false,
): AyahColors {
    val colors = ornamentColors(ornaments)
    return when {
        dark -> if (blackBackground) colors.black else colors.dark
        whiteBackground -> colors.white
        creamBackground -> colors.cream
        else -> colors.light
    }
}

/** The Material roles of the same theme. The background of the page does not reach them. */
internal fun colorScheme(
    dark: Boolean,
    ornaments: OrnamentStyle,
): ColorScheme = ornamentColors(ornaments).let { if (dark) it.darkScheme else it.lightScheme }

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
    whiteBackground: Boolean = false,
    ornaments: OrnamentStyle = OrnamentStyle.CLASSIC,
    creamBackground: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark(isSystemInDarkTheme())
    val layoutDirection = LocalLayoutDirection.current
    val font = rememberAppFont()
    val typography = remember(layoutDirection, font) { expressiveTypography(layoutDirection, font) }
    CompositionLocalProvider(
        LocalAyahColors provides ayahColors(dark, blackBackground, whiteBackground, ornaments, creamBackground),
        LocalRippleThemeConfiguration provides RippleDefaults.InsetFocusRingThemeConfiguration,
    ) {
        MaterialExpressiveTheme(
            motionScheme = MotionScheme.expressive(),
            colorScheme = colorScheme(dark, ornaments),
            typography = typography,
            content = content,
        )
    }
}

// The shorter Typography constructor defaults emphasized styles to the regular ones. The font-family
// overload resolves both sets of Material type tokens.
internal fun expressiveTypography(
    layoutDirection: LayoutDirection,
    fontFamily: FontFamily = FontFamily.Default,
): Typography = Typography(fontFamily = fontFamily).withHeadings().withContentDirection(layoutDirection)

/** The styles that only ever head a screen, a sheet or a dialog, drawn as headings. */
private fun Typography.withHeadings(): Typography =
    copy(
        displayLarge = displayLarge.asHeading(),
        displayMedium = displayMedium.asHeading(),
        displaySmall = displaySmall.asHeading(),
        headlineLarge = headlineLarge.asHeading(),
        headlineMedium = headlineMedium.asHeading(),
        headlineSmall = headlineSmall.asHeading(),
        titleLarge = titleLarge.asHeading(),
        displayLargeEmphasized = displayLargeEmphasized.asHeading(),
        displayMediumEmphasized = displayMediumEmphasized.asHeading(),
        displaySmallEmphasized = displaySmallEmphasized.asHeading(),
        headlineLargeEmphasized = headlineLargeEmphasized.asHeading(),
        headlineMediumEmphasized = headlineMediumEmphasized.asHeading(),
        headlineSmallEmphasized = headlineSmallEmphasized.asHeading(),
        titleLargeEmphasized = titleLargeEmphasized.asHeading(),
    )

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
private fun Typography.withContentDirection(layoutDirection: LayoutDirection): Typography {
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
        displayLargeEmphasized = displayLargeEmphasized.merge(paragraph),
        displayMediumEmphasized = displayMediumEmphasized.merge(paragraph),
        displaySmallEmphasized = displaySmallEmphasized.merge(paragraph),
        headlineLargeEmphasized = headlineLargeEmphasized.merge(paragraph),
        headlineMediumEmphasized = headlineMediumEmphasized.merge(paragraph),
        headlineSmallEmphasized = headlineSmallEmphasized.merge(paragraph),
        titleLargeEmphasized = titleLargeEmphasized.merge(paragraph),
        titleMediumEmphasized = titleMediumEmphasized.merge(paragraph),
        titleSmallEmphasized = titleSmallEmphasized.merge(paragraph),
        bodyLargeEmphasized = bodyLargeEmphasized.merge(paragraph),
        bodyMediumEmphasized = bodyMediumEmphasized.merge(paragraph),
        bodySmallEmphasized = bodySmallEmphasized.merge(paragraph),
        labelLargeEmphasized = labelLargeEmphasized.merge(paragraph),
        labelMediumEmphasized = labelMediumEmphasized.merge(paragraph),
        labelSmallEmphasized = labelSmallEmphasized.merge(paragraph),
    )
}
