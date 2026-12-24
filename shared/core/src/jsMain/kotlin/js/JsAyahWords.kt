@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.listening.AyahFit
import com.haithamassoli.aywabayan.core.listening.AyahWords

/** How the listening screen writes an ayah, in CSS pixels. */
@JsExport
@JsName("AyahFit")
class JsAyahFit internal constructor(
    fit: AyahFit,
) {
    val size: Double = fit.size

    /** The width to break the lines at. */
    val width: Double = fit.width
    val lines: Int = fit.lines

    /** Whether the ayahs before and after it have room around it. */
    val neighbours: Boolean = fit.neighbours
}

/**
 * The text size of the ayah in listening mode, from the width of each of its words and of the [gap] between two at a
 * text size of 1. `scale` is the reader's own text size, 1 by default.
 */
@JsExport
@JsName("AyahWords")
class JsAyahWords(
    widths: DoubleArray,
    gap: Double,
) {
    private val words = AyahWords(widths, gap)

    /** Between the header and the controls, on a stage of [width] × [height] without its margins. */
    fun onStage(
        width: Double,
        height: Double,
        scale: Double,
    ): JsAyahFit = JsAyahFit(words.onStage(width, height, scale))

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
