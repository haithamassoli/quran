package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/**
 * This colour, moved toward black on a light [background] or toward white on a dark one just far enough to stand out
 * from it by [RATIO] (WCAG contrast). The bookmark colours are chosen to be seen on the mushaf page, and some of them,
 * the yellow on a light theme and the purple on a dark one, fade into a control's tinted fill: an icon that carries a
 * control's state must reach 3:1. The hue stays, so a yellow bookmark still reads as the yellow one.
 */
internal fun Color.legibleOn(background: Color): Color {
    val back = background.luminance()
    val toward = if (back > DARK_BELOW) Color.Black else Color.White
    var shade = this
    var step = 0
    while (contrast(shade.luminance(), back) < RATIO && step < STEPS) {
        step++
        shade = lerp(this, toward, step / STEPS.toFloat())
    }
    return shade
}

private fun contrast(
    a: Float,
    b: Float,
): Float = (max(a, b) + FLARE) / (min(a, b) + FLARE)

/** What WCAG asks of an icon that carries a control's state. */
private const val RATIO = 3f

/** The ambient light WCAG adds to both luminances, so that black against black is not an infinite ratio. */
private const val FLARE = 0.05f

/** Below this luminance a background counts as dark: the point where black and white text contrast alike with it. */
private const val DARK_BELOW = 0.179f

/** How finely the colour moves: in twentieths, small enough that no shade goes much past the ratio. */
private const val STEPS = 20
