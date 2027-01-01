package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.SurahPalette
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.DarkAyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.LocalAyahColors

/**
 * The sheets of the listening screen wear the scene's colours instead of the app's light or dark theme, as a music
 * player's sheets take the colours of the album: a surface of the surah's darkest colour lifted a little towards its
 * light, pearl text, rows of pearl glass, the surah's accent for what is chosen, and gold where the scene uses it.
 *
 * Both the Material colour scheme and the app's own tokens are set again, so the controls the sheets share with the
 * rest of the app (connected buttons, segmented rows, radios, the search field, the timer's ring) follow without a
 * colour of their own. The sheet is opaque: the sky at noon behind it never weakens its text. The palette moves into
 * the next surah's with the recitation, as the scene does. The speed sheet opened from the reader's recitation row
 * keeps the app's theme: it opens over the mushaf, not over the scene.
 */
@Composable
internal fun ListeningSheetTheme(
    surah: Int,
    content: @Composable () -> Unit,
) = SceneTheme(animatedPalette(surah), content)

/** The same over any [palette]: «الإذاعة» has one for each of its sections. */
@Composable
internal fun SceneTheme(
    palette: SurahPalette,
    content: @Composable () -> Unit,
) {
    val sheet = remember(palette) { SheetColors(palette) }
    CompositionLocalProvider(LocalAyahColors provides sheet.tokens) {
        MaterialExpressiveTheme(
            colorScheme = sheet.scheme,
            motionScheme = MaterialTheme.motionScheme,
            shapes = MaterialTheme.shapes,
            typography = MaterialTheme.typography,
            content = content,
        )
    }
}

/** The colours of a listening sheet over [palette]. Each one is checked against its text in the palette test. */
@Immutable
internal class SheetColors(
    palette: SurahPalette,
) {
    /** The sheet itself. */
    val surface = lerp(palette.base, palette.mid, LIFT)

    /** A row or a field on it: a pane of pearl glass. */
    val glass = lerp(surface, Pearl, GLASS)

    /** A connected button or a tile at rest, a little lighter than a row. */
    val pane = lerp(surface, Pearl, PANE)

    /** The chosen row: the surah's accent through the glass. */
    val chosen = lerp(surface, palette.accent, CHOSEN)

    /** Second lines and hints. */
    val secondary = lerp(Pearl, surface, MUTED)

    val accent = palette.accent

    val scheme: ColorScheme =
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.base,
            primaryContainer = chosen,
            onPrimaryContainer = Pearl,
            inversePrimary = palette.mid,
            secondary = palette.accent,
            onSecondary = palette.base,
            secondaryContainer = pane,
            onSecondaryContainer = Pearl,
            tertiary = Gold,
            onTertiary = DeepInk,
            tertiaryContainer = lerp(surface, Gold, CHOSEN),
            onTertiaryContainer = Pearl,
            background = surface,
            onBackground = Pearl,
            surface = surface,
            onSurface = Pearl,
            surfaceVariant = pane,
            onSurfaceVariant = secondary,
            surfaceTint = Color.Transparent,
            inverseSurface = Pearl,
            inverseOnSurface = DeepInk,
            error = SheetError,
            onError = palette.base,
            errorContainer = lerp(surface, SheetError, CHOSEN),
            onErrorContainer = Pearl,
            outline = Pearl.copy(alpha = OUTLINE),
            outlineVariant = Pearl.copy(alpha = SEPARATOR),
            scrim = Color.Black,
            surfaceBright = pane,
            surfaceDim = surface,
            surfaceContainerLowest = surface,
            surfaceContainerLow = surface,
            surfaceContainer = glass,
            surfaceContainerHigh = glass,
            surfaceContainerHighest = pane,
        )

    val tokens: AyahColors =
        DarkAyahColors.copy(
            tint = palette.accent,
            tintHighlight = chosen,
            text = Pearl,
            textLegacy = Pearl,
            main = Pearl,
            secondaryText = secondary,
            tertiaryText = lerp(Pearl, surface, FAINT),
            redText = SheetError,
            groupedBackground = surface,
            secondaryGroupedBackground = glass,
            dialogBackground = surface,
            groupedAccessory = secondary,
            tertiaryBackground = pane,
            selection = chosen,
            separator = Pearl.copy(alpha = SEPARATOR),
            sliderTrack = pane,
            controlFill = pane,
            dialogScrim = Color.Black.copy(alpha = SCRIM),
        )
}

/** Behind a listening sheet: dim enough to set it apart, light enough to keep the scene in view. */
internal const val SCRIM = 0.45f

/** Material's error tone for dark surfaces: above 4.5:1 on every palette's surface. */
private val SheetError = Color(0xFFFFB4AB)
private const val LIFT = 0.14f
private const val GLASS = 0.08f
private const val PANE = 0.14f
private const val CHOSEN = 0.26f
private const val MUTED = 0.24f
private const val FAINT = 0.5f
private const val OUTLINE = 0.4f
private const val SEPARATOR = 0.14f
