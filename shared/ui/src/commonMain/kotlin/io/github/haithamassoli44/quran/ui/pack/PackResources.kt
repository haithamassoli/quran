package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.font.FontFamily
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.data.pack.PackFont
import kotlinx.coroutines.CancellationException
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
            value =
                try {
                    fonts.family(font)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A broken font must not take the screen down; the default font is a usable fallback.
                    logger.e(e) { "Could not load ${font.fileName}" }
                    null
                }
        }
    }
    return family
}
