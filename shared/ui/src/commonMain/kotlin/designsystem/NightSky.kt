// The gradient stops, glow centres and star positions are artwork in fractions of the canvas, shared with thumbnails.
@file:Suppress("MagicNumber")

package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.random.Random

/*
 * The fixed palette of the scenes. Every scene is dark in every theme, so the text and controls drawn on it use these
 * colours instead of the theme's: the listening screen and the tour's listening lesson.
 */
internal val Pearl = Color(0xFFFFF7DE)
internal val Gold = Color(0xFFFFDA93)
internal val DeepInk = Color(0xFF101929)

/**
 * The scenes behind the listening screen. They are quiet on purpose: soft light and at most a faint pattern, never a
 * picture that competes with the ayah. Each keeps [Pearl] text above 4.5:1 everywhere text can stand.
 */
internal enum class NightScene {
    /** The colours of the surah being heard, as its artwork shows them. */
    SURAH,

    /** The sky of the hour, from fajr to the night, without sun or landscape. */
    SKY,

    /** A faint eight-pointed star pattern in gold on deep green. */
    PATTERN,

    /** Almost black, for the night and OLED screens. */
    INK,
}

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
 * [scene] behind light text: [phase] of the day for [NightScene.SKY], [palette] for [NightScene.SURAH]. The pattern
 * and the stars are built once per size, so a new phase or palette only repaints the gradients.
 */
@Composable
internal fun NightSky(
    scene: NightScene,
    phase: Float,
    modifier: Modifier = Modifier,
    palette: SurahPalette = surahPalette(1),
) {
    val light = remember(scene, phase) { if (scene == NightScene.SKY) skyAt(phase) else null }
    Spacer(
        modifier.drawWithCache {
            val pattern =
                if (scene == NightScene.SKY ||
                    scene == NightScene.INK
                ) {
                    null
                } else {
                    girih(size, PatternCell.toPx())
                }
            onDrawBehind {
                when (scene) {
                    NightScene.SURAH -> surah(palette, pattern)
                    NightScene.SKY -> sky(light ?: skyAt(phase))
                    NightScene.PATTERN -> ornament(pattern)
                    NightScene.INK -> ink()
                }
            }
        },
    )
}

/**
 * The surah's base, lit from the upper corner by its middle colour and from the side by a breath of its accent, as
 * a blurred cover lights a music player, with the artwork's own pattern barely there.
 */
private fun DrawScope.surah(
    palette: SurahPalette,
    pattern: Path?,
) {
    val floor = lerp(palette.base, Color.Black, 0.45f)
    drawRect(Brush.verticalGradient(listOf(palette.base, floor)))
    glow(palette.mid, Offset(size.width * 0.85f, size.height * 0.05f), size.maxDimension * 0.62f, 0.85f)
    glow(palette.accent, Offset(size.width * 0.1f, size.height * 0.55f), size.maxDimension * 0.42f, 0.14f)
    pattern?.let { drawPath(it, palette.accent, alpha = 0.06f, style = Stroke(1.dp.toPx())) }
    // The controls stand on the lower half: keep it the darkest.
    drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f)))
}

/**
 * The sky of the hour, darkened toward the night so that noon stays a calm blue, with its horizon as a soft glow
 * from below and stars after sunset.
 */
private fun DrawScope.sky(light: Light) {
    val zenith = lerp(light.zenith, DeepInk, 0.3f)
    val sky = lerp(light.sky, DeepInk, 0.35f)
    drawRect(Brush.verticalGradient(0f to zenith, 0.6f to sky, 1f to lerp(zenith, Color.Black, 0.4f)))
    // At 0.3 the brightest horizon (noon's) still leaves Pearl above 4.5:1 where the controls are.
    glow(light.horizon, Offset(size.width / 2, size.height), size.maxDimension * 0.6f, 0.3f)
    if (light.night > 0f) stars(light.night)
    drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f)))
}

private fun DrawScope.ornament(pattern: Path?) {
    drawRect(OrnamentGround)
    glow(OrnamentLight, Offset(size.width / 2, size.height * 0.35f), size.maxDimension * 0.5f, 1f)
    pattern?.let { drawPath(it, Gold, alpha = 0.14f, style = Stroke(1.dp.toPx())) }
    drawRect(
        Brush.radialGradient(
            0.55f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.5f),
            center = Offset(size.width / 2, size.height * 0.45f),
            radius = size.maxDimension * 0.7f,
        ),
    )
}

private fun DrawScope.ink() = drawRect(Brush.verticalGradient(listOf(InkTop, Color.Black)))

private fun DrawScope.glow(
    color: Color,
    center: Offset,
    radius: Float,
    alpha: Float,
) = drawRect(Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center, radius))

private fun DrawScope.stars(night: Float) {
    // A fixed seed keeps the stars where they are while the sky changes colour.
    val random = Random(115)
    repeat(64) {
        val location = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height * 0.55f)
        val brightness = random.nextFloat()
        drawCircle(Pearl.copy(alpha = brightness * night * 0.6f), (0.25f + brightness * 0.8f).dp.toPx(), location)
    }
}

/**
 * Eight-pointed stars on a square grid, each a square over the same square turned by 45 degrees around a small ring:
 * the girih of Islamic tiling, in one path.
 */
internal fun girih(
    size: Size,
    cell: Float,
): Path {
    val path = Path()
    val columns = ceil(size.width / cell).toInt()
    val rows = ceil(size.height / cell).toInt()
    val half = cell / 4
    val diagonal = cell * 0.354f
    for (row in 0..rows) {
        for (column in 0..columns) {
            val x = column * cell + cell / 2
            val y = row * cell + cell / 2
            path.moveTo(x - half, y - half)
            path.lineTo(x + half, y - half)
            path.lineTo(x + half, y + half)
            path.lineTo(x - half, y + half)
            path.close()
            path.moveTo(x, y - diagonal)
            path.lineTo(x + diagonal, y)
            path.lineTo(x, y + diagonal)
            path.lineTo(x - diagonal, y)
            path.close()
        }
    }
    return path
}

private val PatternCell = 44.dp
private val OrnamentGround = Color(0xFF08211A)
private val OrnamentLight = Color(0xFF134636)
private val InkTop = Color(0xFF121418)
