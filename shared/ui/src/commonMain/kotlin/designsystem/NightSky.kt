// The curves, horizon stops and star positions are artwork in fractions of the canvas, shared with its thumbnails.
@file:Suppress("MagicNumber")

package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/*
 * The fixed palette of the night sky. The sky is dark in every theme, so the text and controls drawn on it use these
 * colours instead of the theme's: the listening screen and the tour's listening lesson.
 */
internal val Pearl = Color(0xFFFFF7DE)
internal val Gold = Color(0xFFFFDA93)
internal val DeepInk = Color(0xFF101929)

/** The scenes of the sky; the listening screen offers each one as a background. */
internal enum class NightScene { SKY, AURORA, DUNES, INK }

private data class Light(
    val zenith: Color,
    val sky: Color,
    val horizon: Color,
    val night: Float = 0f,
)

// Fajr, sunrise, noon, asr, sunset, isha, midnight, then the same dawn for a continuous seam.
private val dawn = Light(Color(0xFF191F44), Color(0xFF493F71), Color(0xFFEA9187), 0.65f)
private val daylight =
    listOf(
        dawn,
        Light(Color(0xFF273657), Color(0xFF8D5262), Color(0xFFFFC280)),
        Light(Color(0xFF12375A), Color(0xFF136589), Color(0xFF86EBE7)),
        Light(Color(0xFF193D54), Color(0xFF306C76), Color(0xFFFFD9A0)),
        Light(Color(0xFF231D41), Color(0xFF74405C), Color(0xFFFF9864)),
        Light(Color(0xFF090F29), Color(0xFF273364), Color(0xFF967AC0), 1f),
        Light(Color(0xFF050D20), Color(0xFF142D4A), Color(0xFF398AA1), 1f),
        dawn,
    )

private fun skyAt(phase: Float): Light {
    val segment = phase.toInt().coerceIn(0, daylight.lastIndex - 1)
    val amount = (phase - segment).coerceIn(0f, 1f)
    val a = daylight[segment]
    val b = daylight[segment + 1]
    return Light(
        lerp(a.zenith, b.zenith, amount),
        lerp(a.sky, b.sky, amount),
        lerp(a.horizon, b.horizon, amount),
        a.night + (b.night - a.night) * amount,
    )
}

/**
 * A sky behind light text, at [phase] of the day for [NightScene.SKY]. Keep the crest of the light below the text
 * and the transport controls on the darkest foreground layer.
 */
@Composable
internal fun NightSky(
    scene: NightScene,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val light =
        remember(scene, phase) {
            when (scene) {
                NightScene.SKY -> skyAt(phase)
                NightScene.AURORA -> Light(Color(0xFF051B2D), Color(0xFF10484C), Color(0xFF57E8CA), 1f)
                NightScene.DUNES -> Light(Color(0xFF361E31), Color(0xFF833E35), Color(0xFFF9B65F))
                NightScene.INK -> Light(Color.Black, Color(0xFF101216), Color(0xFF26292D))
            }
        }
    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(
                0f to light.zenith,
                0.42f to light.sky,
                0.62f to light.horizon,
                0.72f to light.zenith,
                1f to Color.Black,
            ),
        )
        if (light.night > 0f) stars(light.night)
        when (scene) {
            NightScene.INK -> rosette()
            NightScene.AURORA -> aurora()
            NightScene.SKY, NightScene.DUNES -> landscape(light)
        }
        // The controls fill the lower half and their labels sit on the sky itself. At 0.55 the brightest horizon
        // (noon's, and the aurora's band) and the sun's disc keep Pearl text above 4.5:1.
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.42f to Color.Black.copy(alpha = 0.18f),
                0.52f to Color.Black.copy(alpha = 0.55f),
                0.6f to Color.Black.copy(alpha = 0.55f),
                0.8f to Color.Black.copy(alpha = 0.55f),
                1f to Color.Black.copy(alpha = 0.4f),
            ),
        )
    }
}

private fun DrawScope.stars(night: Float) {
    // Fixed seed prevents stars from moving when the sky changes colour.
    val random = Random(115)
    repeat(96) {
        val location = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height * 0.57f)
        val brightness = random.nextFloat()
        drawCircle(Pearl.copy(alpha = brightness * night * 0.72f), (0.25f + brightness).dp.toPx(), location)
    }
}

private fun DrawScope.landscape(light: Light) {
    val w = size.width
    val h = size.height
    val sun = Offset(w * 0.23f, h * 0.57f)
    val radius = size.minDimension * 0.055f
    drawCircle(Brush.radialGradient(listOf(Pearl, Color.Transparent), sun, radius * 5), radius * 5, sun, 0.42f)
    drawCircle(Pearl, radius, sun, 0.91f)
    if (light.night > 0f) {
        drawCircle(
            lerp(light.sky, light.horizon, 0.74f),
            radius,
            sun + Offset(radius * 0.5f, -radius * 0.32f),
            light.night,
        )
    }
    repeat(4) { ridge ->
        val y = (0.59f + ridge * 0.031f) * h
        val wave = (if (ridge % 2 == 0) 1 else -1) * h * 0.062f
        val path =
            Path().apply {
                moveTo(0f, y - wave)
                cubicTo(w * 0.22f, y, w * 0.29f, y + wave, w * 0.57f, y)
                cubicTo(w * 0.8f, y - wave, w * 0.9f, y - wave, w, y - wave * 0.6f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
        val tone = lerp(light.horizon, light.zenith, 0.54f + ridge * 0.15f)
        drawPath(path, Brush.verticalGradient(listOf(tone, Color.Black), y - h * 0.03f, h * 1.09f))
    }
}

private fun DrawScope.aurora() {
    val w = size.width
    val h = size.height
    repeat(32) { i ->
        val t = i / 32f
        val ribbon =
            Path().apply {
                moveTo(-w * 0.1f, h * (0.09f + t * 0.27f))
                cubicTo(w * 0.32f, h * 0.31f, w * 0.53f, h * (0.82f - t * 0.15f), w * 1.1f, h * (0.22f + t * 0.2f))
            }
        drawPath(
            ribbon,
            lerp(Color(0xFF9B65F4), Color(0xFF64FFD2), t),
            alpha = 0.065f,
            style = Stroke(w * 0.044f),
        )
    }
}

private fun DrawScope.rosette() {
    val radius = size.minDimension * 0.64f
    val pivot = Offset(center.x, size.height * 0.4f)
    val petal =
        Path().apply {
            moveTo(pivot.x, pivot.y - radius)
            relativeLineTo(radius * 0.4f, radius * 0.6f)
            relativeLineTo(-radius * 0.4f, radius * 0.8f)
            relativeLineTo(-radius * 0.4f, -radius * 0.8f)
            close()
        }
    repeat(16) { i ->
        rotate(i * 22.5f, pivot) {
            drawPath(petal, Gold.copy(alpha = 0.11f), style = Stroke(0.8.dp.toPx()))
        }
    }
}
