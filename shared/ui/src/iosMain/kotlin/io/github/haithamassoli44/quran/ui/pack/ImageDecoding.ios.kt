package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.compose.resources.decodeToImageBitmap

// Skia decodes to N32; the SrcIn tint only reads its alpha, so the result draws the same as an A8 mask.
internal actual fun decodeLineMask(bytes: ByteArray): ImageBitmap = bytes.decodeToImageBitmap()
