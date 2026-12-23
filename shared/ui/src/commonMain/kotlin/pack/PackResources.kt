package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.font.FontFamily
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import org.koin.compose.koinInject

/**
 * A font of the data pack as a Compose [FontFamily], loaded once per process and cached.
 * Returns `null` while loading or when the pack has no such font; callers fall back to the default font.
 * Implemented by the reader feature (it also loads line images and ornaments).
 */
@Composable
fun rememberPackFont(font: PackFont): FontFamily? {
    val fonts = koinInject<PackFontCache>()
    val logger = koinInject<Logger>()
    val family by produceState(initialValue = fonts.loaded(font), font, fonts) {
        if (value == null) {
            value = attemptOrNull({ fonts.family(font) }) { e -> logger.e(e) { "Could not load ${font.fileName}" } }
        }
    }
    return family
}

/**
 * The mushaf's font for a text of the Quran, the system's while it loads or when the pack has none: without a family of
 * its own, a text takes the interface font from the theme, which has no glyphs for the signs of the mushaf.
 */
@Composable
fun rememberQuranFont(): FontFamily = rememberPackFont(PackFont.HAFS) ?: FontFamily.Default
