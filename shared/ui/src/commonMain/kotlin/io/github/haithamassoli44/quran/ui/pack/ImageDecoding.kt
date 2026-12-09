package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * Decodes a black-on-transparent line image into a bitmap whose alpha channel is all that matters: the page
 * tints it with the text colour (`BlendMode.SrcIn`), as the Ayah app does with `Bitmap.extractAlpha()`.
 * Platforms that can store 8-bit alpha bitmaps do so, which takes a quarter of the memory of ARGB.
 */
internal expect fun decodeLineMask(bytes: ByteArray): ImageBitmap

/** Decodes a full-colour ornament PNG. Ornaments are drawn untinted. */
internal fun decodeOrnament(bytes: ByteArray): ImageBitmap = bytes.decodeToImageBitmap()
