package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult

/** Puts the glow of an ayah on the screen. */
internal fun interface GlowDrawing {
    /**
     * @param letters whose shadow [glow] draws, in a colour and a strength that stay the same.
     * @param blur the radius of that shadow in pixels.
     */
    fun DrawScope.draw(
        letters: TextLayoutResult,
        blur: Float,
        glow: DrawScope.() -> Unit,
    )
}

/**
 * For one ayah. On iOS a drawing is worked out again in every frame of the window, and the scene behind the ayah asks
 * for ten a second: the blur took most of the work of the screen at rest, so the glow is kept as a picture there. On
 * Android it is drawn as it is: nobody has measured that a picture would be less work for its renderer.
 */
@Composable
internal expect fun rememberGlowDrawing(): GlowDrawing
