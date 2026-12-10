package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Decodes a black-on-transparent line image into a bitmap whose alpha channel is all that matters: the page
 * tints it with the text colour (`BlendMode.SrcIn`), as the Ayah app does with `Bitmap.extractAlpha()`.
 * Both platforms keep it as an 8-bit alpha bitmap (`ImageBitmapConfig.Alpha8`), a quarter of the memory of ARGB
 * and of the texture uploaded when it is first drawn: about 334 KB for a 1440×232 line, 5 MB for a page.
 */
internal expect fun decodeLineMask(bytes: ByteArray): ImageBitmap

/**
 * Decodes a full-colour ornament PNG (frames are drawn untinted). Platforms that can upload a bitmap to the GPU
 * ahead of time do so here, on the decoding thread, instead of in the first frame that draws it.
 */
internal expect fun decodeOrnament(bytes: ByteArray): ImageBitmap
