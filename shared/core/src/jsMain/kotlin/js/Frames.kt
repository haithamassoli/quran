@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.mushaf.FrameKind
import com.haithamassoli.aywabayan.core.mushaf.FramePaint
import com.haithamassoli.aywabayan.core.mushaf.paintFrame as corePaintFrame

/**
 * Repaints a day frame of the pack in other colours, in place. [pixels] is the buffer of an `ImageData` as an
 * `Int32Array`, [width] its width, [frame] `"surah"`, `"ayah"` or `"page"`, and [paint] the name of a
 * [FramePaint] in small letters, such as `"green"`.
 */
@JsExport
fun paintFrame(
    pixels: IntArray,
    width: Int,
    frame: String,
    paint: String,
    night: Boolean,
) {
    val kind = FrameKind.entries.first { it.name.equals(frame, ignoreCase = true) }
    val colours = FramePaint.entries.first { it.name.equals(paint, ignoreCase = true) }
    swapRedAndBlue(pixels)
    corePaintFrame(pixels, width, kind, colours, night)
    swapRedAndBlue(pixels)
}

/** A canvas holds RGBA bytes, which every browser's little-endian integers read as ABGR; the core takes ARGB. */
private fun swapRedAndBlue(pixels: IntArray) {
    for (at in pixels.indices) {
        val pixel = pixels[at]
        pixels[at] =
            (pixel and ALPHA_AND_GREEN) or ((pixel and LOW) shl RED) or ((pixel ushr RED) and LOW)
    }
}

private const val ALPHA_AND_GREEN = 0xFF00FF00.toInt()
private const val LOW = 0xFF
private const val RED = 16
