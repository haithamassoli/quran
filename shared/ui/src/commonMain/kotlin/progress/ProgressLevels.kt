package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/**
 * The colours of the levels of a day, from none to most: [none], then the accent from pale to full. Between the two
 * accents of the theme, so that every «السمة» and every background has its own.
 */
internal fun levelColors(
    scheme: ColorScheme,
    none: Color,
): List<Color> =
    listOf(
        none,
        lerp(scheme.primaryContainer, scheme.primary, PALE),
        lerp(scheme.primaryContainer, scheme.primary, MIDDLE),
        scheme.primary,
    )

/** [levelColors] on a card. */
@Composable
internal fun rememberLevelColors(none: Color = AyWaBayanThemeTokens.colors.selection): List<Color> {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme, none) { levelColors(scheme, none) }
}

private const val PALE = 0.25f
private const val MIDDLE = 0.62f
