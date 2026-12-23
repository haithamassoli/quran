@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.mushaf.FrameKind
import com.haithamassoli.aywabayan.core.mushaf.paintGreen as corePaintGreen

/**
 * Repaints a day frame of the pack in the green theme, in place. [pixels] is the buffer of an `ImageData` as an
 * `Int32Array`, [width] its width, and [frame] `"surah"`, `"ayah"` or `"page"`.
 */
@JsExport
fun paintGreen(
    pixels: IntArray,
    width: Int,
    frame: String,
    night: Boolean,
) {
    val kind = FrameKind.entries.first { it.name.equals(frame, ignoreCase = true) }
    swapRedAndBlue(pixels)
    corePaintGreen(pixels, width, kind, night)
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
