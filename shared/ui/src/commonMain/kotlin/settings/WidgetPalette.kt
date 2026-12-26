package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AppColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.isPhoneDark
import com.haithamassoli.aywabayan.ui.designsystem.theme.ornamentColors
import com.haithamassoli.aywabayan.ui.widgets.WidgetAppearance
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import org.koin.mp.KoinPlatform

/**
 * The colours of a home-screen widget, for the widget and for its picture in the gallery. The roles are those of
 * Android's `values/colors.xml` and of `Tones` in the iOS widgets (`WidgetDesign.swift`).
 */
data class WidgetPalette(
    val panel: Color,
    val tile: Color,
    val text: Color,
    val secondaryText: Color,
    val accent: Color,
    val onAccent: Color,
    val track: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val tertiary: Color,
    val onTertiary: Color,
    /** Of the large cookie behind a text: Android before 12 has none, as nothing cuts it there. */
    val decorAlpha: Float = 0.07f,
)

/** On a see-through panel every text has the strongest colour: the wallpaper can come near the others. */
fun WidgetColors.seeThrough(): WidgetColors = WidgetColors(light.seeThrough(), dark.seeThrough())

private fun WidgetPalette.seeThrough(): WidgetPalette =
    copy(secondaryText = text, onPrimary = text, onSecondary = text, onTertiary = text)

/**
 * The same for the colours of the wallpaper, but for the texts on their containers: with the high contrast of Android
 * 14 a container comes near the ordinary text, and only its own text stands out from it.
 */
private fun WidgetPalette.seeThroughWallpaper(): WidgetPalette = copy(secondaryText = text)

/** A widget by day and by night. */
data class WidgetColors(
    val light: WidgetPalette,
    val dark: WidgetPalette,
) {
    fun on(isDark: Boolean): WidgetPalette = if (isDark) dark else light

    /** The same by day and by night, unless it follows the phone. */
    fun shaded(appearance: WidgetAppearance): WidgetColors =
        when (appearance) {
            WidgetAppearance.AUTO -> this
            WidgetAppearance.LIGHT -> copy(dark = light)
            WidgetAppearance.DARK -> copy(light = dark)
        }
}

/**
 * The wallpaper's colours, which the widgets can take from Android 12 on: the Android app registers this in Koin. Before
 * it, and on iOS, nothing is registered.
 */
interface WidgetColorHost {
    fun palette(dark: Boolean): WidgetPalette
}

/**
 * The widgets in the colours of [style]. In the green one they have greens of their own: the app keeps its cream and
 * charcoal there and colours only the frames of the page, which a widget does not have.
 */
internal fun widgetColors(style: OrnamentStyle): WidgetColors =
    if (style == OrnamentStyle.GREEN) {
        WidgetColors(Greens, DarkGreens)
    } else {
        ornamentColors(style).let { WidgetColors(it.light.forWidgets(), it.dark.forWidgets()) }
    }

/** A widget is a small grouped screen: a ground, cards on it, and the containers of the accents. */
private fun AppColors.forWidgets() =
    WidgetPalette(
        panel = tokens.groupedBackground,
        tile = tokens.secondaryGroupedBackground,
        text = tokens.text,
        secondaryText = tokens.secondaryText,
        accent = scheme.primary,
        onAccent = scheme.onPrimary,
        track = tokens.sliderTrack,
        primary = scheme.primaryContainer,
        onPrimary = scheme.onPrimaryContainer,
        secondary = scheme.secondaryContainer,
        onSecondary = scheme.onSecondaryContainer,
        tertiary = scheme.tertiaryContainer,
        onTertiary = scheme.onTertiaryContainer,
    )

/** The colours [widget] has on this phone, as light or dark as it is there. */
@Composable
internal fun rememberWidgetPalette(widget: HomeWidget): WidgetPalette {
    val phoneDark = isPhoneDark()
    val saved by WidgetLooks.state.collectAsStateWithLifecycle()
    return remember(widget, phoneDark, saved) {
        val look = saved.of(widget)
        if (WidgetLooks.host?.colors == false) {
            (if (phoneDark) DarkGreens else Greens).copy(decorAlpha = 0f)
        } else {
            // `null` is the wallpaper; without its colours a widget has those of the app.
            val colors = saved.colors(widget)
            val wallpaper = if (colors == null) wallpaperPalette(look.shade.isDark(phoneDark)) else null
            val seeThrough = look.transparency > 0
            if (wallpaper != null) {
                if (seeThrough) wallpaper.seeThroughWallpaper() else wallpaper
            } else {
                val own = colors ?: widgetColors(OrnamentStyle.fromId(saved.app)).shaded(look.shade)
                (if (seeThrough) own.seeThrough() else own).on(phoneDark)
            }
        }
    }
}

internal fun wallpaperPalette(dark: Boolean): WidgetPalette? =
    KoinPlatform.getKoinOrNull()?.getOrNull<WidgetColorHost>()?.palette(dark)

internal fun WidgetAppearance.isDark(phoneDark: Boolean): Boolean =
    when (this) {
        WidgetAppearance.AUTO -> phoneDark
        WidgetAppearance.LIGHT -> false
        WidgetAppearance.DARK -> true
    }

private val Greens =
    WidgetPalette(
        panel = Color(0xFFECF4EE),
        tile = Color(0xFFFBFFFC),
        text = Color(0xFF142D25),
        secondaryText = Color(0xFF466458),
        accent = Color(0xFF115E47),
        onAccent = Color(0xFFFFFFFF),
        track = Color(0xFFCFE3D7),
        primary = Color(0xFFBFE8D2),
        onPrimary = Color(0xFF00211A),
        secondary = Color(0xFFD8EADF),
        onSecondary = Color(0xFF142D25),
        tertiary = Color(0xFFFBE7BE),
        onTertiary = Color(0xFF3A2B00),
    )

private val DarkGreens =
    WidgetPalette(
        panel = Color(0xFF181F1D),
        tile = Color(0xFF26302C),
        text = Color(0xFFF1F7F4),
        secondaryText = Color(0xFFC2D3CC),
        accent = Color(0xFF91E0BD),
        onAccent = Color(0xFF003828),
        track = Color(0xFF3B5148),
        primary = Color(0xFF1C4D3C),
        onPrimary = Color(0xFFCDF3E0),
        secondary = Color(0xFF2D453B),
        onSecondary = Color(0xFFDCEEE3),
        tertiary = Color(0xFF4A3B12),
        onTertiary = Color(0xFFFBE7BE),
    )
