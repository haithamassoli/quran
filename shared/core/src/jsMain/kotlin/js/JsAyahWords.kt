@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.listening.AyahFit
import com.haithamassoli.aywabayan.core.listening.AyahWords
import com.haithamassoli.aywabayan.core.listening.ayahListSize as listSize

/** How the listening screen writes the ayah at rest, in CSS pixels. */
@JsExport
@JsName("AyahFit")
class JsAyahFit internal constructor(
    fit: AyahFit,
) {
    val size: Double = fit.size

    /** The width to break the lines at. */
    val width: Double = fit.width
    val lines: Int = fit.lines
}

/**
 * The text size of the ayah at rest in listening mode, from the width of each of its words and of the [gap] between two at a
 * text size of 1. `scale` is the reader's own text size, 1 by default.
 */
@JsExport
@JsName("AyahWords")
class JsAyahWords(
    widths: DoubleArray,
    gap: Double,
) {
    private val words = AyahWords(widths, gap)

    /** Alone on a screen of [width] × [height]. */
    fun atRest(
        width: Double,
        height: Double,
        scale: Double,
    ): JsAyahFit = JsAyahFit(words.atRest(width, height, scale))
}

/** The text size of the line that names the surah and the ayah on a screen of [width] × [height] at rest. */
@JsExport
fun restCaptionSize(
    width: Double,
    height: Double,
    scale: Double,
): Double = AyahWords.captionSize(width, height, scale)

/** The text size of the ayahs in the list, in lines of [width] in a window whose [shortSide] is the shorter one. */
@JsExport
fun ayahListSize(
    shortSide: Double,
    width: Double,
    scale: Double,
): Double = listSize(shortSide, width, scale)
