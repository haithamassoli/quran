package io.github.haithamassoli44.quran.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.compose.resources.decodeToImageBitmap

// Skia decodes to N32; the SrcIn tint only reads its alpha, so the result draws the same as an A8 mask.
internal actual fun decodeLineMask(bytes: ByteArray): ImageBitmap = bytes.decodeToImageBitmap()

// Skia uploads a raster image when it is first drawn; there is no earlier hook to call.
internal actual fun decodeOrnament(bytes: ByteArray): ImageBitmap = bytes.decodeToImageBitmap()
