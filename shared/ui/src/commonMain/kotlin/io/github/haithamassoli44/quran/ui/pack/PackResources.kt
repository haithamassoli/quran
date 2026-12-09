package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import io.github.haithamassoli44.quran.data.pack.PackFont

/**
 * A font of the data pack as a Compose [FontFamily], loaded once per process and cached.
 * Returns `null` while loading or when the pack has no such font; callers fall back to the default font.
 * Implemented by the reader feature (it also loads line images and ornaments).
 */
@Composable
fun rememberPackFont(font: PackFont): FontFamily? = TODO("reader agent")
