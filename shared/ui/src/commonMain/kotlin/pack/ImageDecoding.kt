package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect

/**
 * Decodes a black-on-transparent line image into a bitmap whose alpha channel is all that matters: the page
 * tints it with the text colour (`BlendMode.SrcIn`), as the Ayah app does with `Bitmap.extractAlpha()`.
 * Both platforms keep it as an 8-bit alpha bitmap (`ImageBitmapConfig.Alpha8`), a quarter of the memory of ARGB
 * and of the texture uploaded when it is first drawn: about 334 KB for a 1440×232 line, 5 MB for a page.
 */
internal expect fun decodeLineMask(bytes: ByteArray): ImageBitmap

/**
 * A [width]×[height] alpha bitmap with each line mask of [lines] copied into its rectangle, for [stackLineMasks]: as
 * it is when they are the same size, each 2×2 block averaged when the rectangle is half the size, as bilinear
 * filtering would. It may release a line once copied ([releaseLineMask] must then do nothing to it). Platform code,
 * as it runs on a background thread before any Compose UI may exist. The result
 * is ready to draw: immutable where a mutable bitmap would be copied on every draw (iOS), handed to the render thread
 * to upload now where that can be done ahead of the first frame that draws it (Android's `prepareToDraw`).
 */
internal expect fun drawLineAtlas(
    width: Int,
    height: Int,
    lines: List<Pair<ImageBitmap, IntRect>>,
): ImageBitmap

/** Frees a line mask [stackLineMasks] has copied, without waiting for the collector (iOS's native memory). */
internal expect fun releaseLineMask(mask: ImageBitmap)

/**
 * Decodes a full-colour ornament PNG (frames are drawn untinted). Platforms that can start the GPU upload of a
 * bitmap ahead of time (Android's `prepareToDraw`, which hands it to the render thread) do so here, instead of in
 * the first frame that draws it.
 */
internal expect fun decodeOrnament(bytes: ByteArray): ImageBitmap

/** The pixels of a pack image in full colour, to paint, cut or shrink before they become the image that is drawn. */
internal expect fun decodeOrnamentPixels(bytes: ByteArray): OrnamentPixels

/** These pixels as an image to draw. */
internal expect fun OrnamentPixels.toImageBitmap(): ImageBitmap
