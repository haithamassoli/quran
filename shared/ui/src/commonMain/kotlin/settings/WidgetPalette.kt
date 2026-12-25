package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.haithamassoli.aywabayan.ui.designsystem.theme.isPhoneDark
import org.koin.mp.KoinPlatform

/**
 * The colours of the home-screen widgets, for their pictures in the gallery. They are the widgets' own and not the
 * app's theme: a widget keeps them whatever «السمة» the reader chose, light or dark as the phone is. The roles are those of Android's
 * `values/colors.xml` and of `Tone` in the iOS widgets (`WidgetDesign.swift`).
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

/**
 * The colours the widgets have on this phone. From Android 12 on they are taken from the wallpaper, so the Android app
 * registers this in Koin; iOS registers nothing, and its widgets keep the greens below.
 */
interface WidgetColorHost {
    fun palette(dark: Boolean): WidgetPalette
}

@Composable
internal fun rememberWidgetPalette(): WidgetPalette {
    val dark = isPhoneDark()
    return remember(dark) {
        KoinPlatform.getKoinOrNull()?.getOrNull<WidgetColorHost>()?.palette(dark) ?: if (dark) DarkGreens else Greens
    }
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
