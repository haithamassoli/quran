// The gradient stops, lights, clouds and stars are artwork in fractions of the canvas, shared with thumbnails.
@file:Suppress("MagicNumber")

package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * The fixed palette of the scenes. Every scene is dark in every theme, so the text and controls drawn on it use these
 * colours instead of the theme's.
 */
internal val Pearl = Color(0xFFFFF7DE)
internal val Gold = Color(0xFFFFDA93)
internal val DeepInk = Color(0xFF101929)

/**
 * The scenes behind the listening screen. They are quiet on purpose: soft light and at most a faint pattern, never a
 * picture that competes with the ayah. Each keeps [Pearl] text above 4.5:1 everywhere text can stand, wherever its
 * lights and clouds have drifted to.
 */
internal enum class NightScene {
    /** The colours of the surah being heard, as its artwork shows them. */
    SURAH,

    /** The sky of the hour, from fajr to the night, with thin clouds and no sun or landscape. */
    SKY,

    /** A faint eight-pointed star pattern in gold on deep green. */
    PATTERN,

    /** Almost black, for the night and OLED screens, and always still. */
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
 * [scene] behind light text: [phase] of the day for [NightScene.SKY], [palette] for [NightScene.SURAH].
 *
 * [clock] is how many seconds the scene has been moving: its lights wander, its clouds pass and its stars twinkle with
 * it, all slowly enough to be felt rather than watched. It is read only while drawing, so a moving scene repaints
 * without recomposing. At 0, the default, it is the still picture of the thumbnails.
 */
@Composable
internal fun NightSky(
    scene: NightScene,
    phase: Float,
    modifier: Modifier = Modifier,
    palette: SurahPalette = surahPalette(1),
    clock: () -> Float = { 0f },
) {
    val light = remember(scene, phase) { if (scene == NightScene.SKY) skyAt(phase) else null }
    // Read while drawing, as the clock is: a colour on its way to the next surah's would build the pattern again.
    val colours by rememberUpdatedState(palette)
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
                    NightScene.SURAH -> surah(colours, pattern, clock())
                    NightScene.SKY -> sky(light ?: skyAt(phase), clock())
                    NightScene.PATTERN -> ornament(pattern, clock())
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
    seconds: Float,
) {
    val floor = lerp(palette.base, Color.Black, 0.45f)
    drawRect(Brush.verticalGradient(listOf(palette.base, floor)))
    glow(palette.mid, wander(0.85f, 0.05f, seconds, 41f, 29f), size.maxDimension * 0.62f, 0.85f)
    glow(palette.accent, wander(0.1f, 0.55f, seconds, 31f, 47f), size.maxDimension * 0.42f, 0.14f)
    pattern?.let { drawPath(it, palette.accent, alpha = 0.06f, style = Stroke(1.dp.toPx())) }
    // The controls stand on the lower half: keep it the darkest.
    drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f)))
}

/**
 * The sky of the hour, darkened toward the night so that noon stays a calm blue, with its horizon as a soft glow
 * from below, stars after sunset and thin clouds that take the horizon's colour.
 */
private fun DrawScope.sky(
    light: Light,
    seconds: Float,
) {
    val zenith = lerp(light.zenith, DeepInk, 0.3f)
    val sky = lerp(light.sky, DeepInk, 0.35f)
    drawRect(Brush.verticalGradient(0f to zenith, 0.6f to sky, 1f to lerp(zenith, Color.Black, 0.4f)))
    // At 0.3 the brightest horizon (noon's) still leaves Pearl above 4.5:1 where the controls are.
    glow(light.horizon, Offset(size.width / 2, size.height), size.maxDimension * 0.6f, 0.3f)
    if (light.night > 0f) stars(light.night, seconds)
    clouds(lerp(light.horizon, Pearl, 0.4f), alpha = 0.09f - 0.05f * light.night, seconds)
    drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f)))
}

/** The gold lines catch the light that wanders behind them. */
private fun DrawScope.ornament(
    pattern: Path?,
    seconds: Float,
) {
    drawRect(OrnamentGround)
    val light = wander(0.5f, 0.35f, seconds, 37f, 53f)
    val reach = size.maxDimension * 0.5f
    glow(OrnamentLight, light, reach, 1f)
    pattern?.let {
        val gilt = Brush.radialGradient(listOf(Gold.copy(alpha = 0.2f), Gold.copy(alpha = 0.1f)), light, reach)
        drawPath(it, gilt, style = Stroke(1.dp.toPx()))
    }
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

/**
 * A light resting at [x] and [y], fractions of the canvas, that wanders around it: once across in [across] seconds and
 * once up and down in [down]. The two never meet at the same place soon, so the path does not look like a loop.
 */
private fun DrawScope.wander(
    x: Float,
    y: Float,
    seconds: Float,
    across: Float,
    down: Float,
) = Offset(
    size.width * (x + 0.14f * sin(TURN * seconds / across)),
    size.height * (y + 0.07f * sin(TURN * seconds / down)),
)

private fun DrawScope.stars(
    night: Float,
    seconds: Float,
) {
    // A fixed seed keeps the stars where they are while the sky changes colour.
    val random = Random(115)
    repeat(64) {
        val location = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height * 0.55f)
        val brightness = random.nextFloat()
        // Each at its own pace and point of it, down to a third of its light and back in four to nine seconds.
        val turn = random.nextFloat() + seconds / (4 + 5 * random.nextFloat())
        val twinkle = 0.67f + 0.33f * cos(TURN * turn)
        drawCircle(
            Pearl.copy(alpha = brightness * night * twinkle * 0.8f),
            (0.25f + brightness * 0.8f).dp.toPx(),
            location,
        )
    }
}

/**
 * A cloud drifting across the upper half: [x] of its way across when the scene starts, at [y] of the height, reaching
 * [reach] to either side and moving by [pace] a second, both fractions of the canvas's longer side.
 */
private class Cloud(
    val x: Float,
    val y: Float,
    val reach: Float,
    val pace: Float,
)

/** One soft round of a cloud, in the cloud's reach: its centre, half its width and how much of the light it takes. */
private class Puff(
    val x: Float,
    val y: Float,
    val radius: Float,
    val light: Float,
)

/** Every puff is the same soft disc, stretched and moved into place, so all the clouds share one shader. */
private fun DrawScope.clouds(
    color: Color,
    alpha: Float,
    seconds: Float,
) {
    val disc =
        Brush.radialGradient(
            0f to color,
            0.35f to color.copy(alpha = 0.72f),
            0.7f to color.copy(alpha = 0.22f),
            1f to color.copy(alpha = 0f),
            center = Offset.Zero,
            radius = DISC,
        )
    for (cloud in Clouds) {
        val reach = cloud.reach * size.maxDimension
        // From fully outside one side to fully outside the other, then around again.
        val way = size.width + 2 * reach
        val x = (cloud.x * way + cloud.pace * size.maxDimension * seconds) % way - reach
        for (puff in Puffs) {
            val radius = puff.radius * reach
            withTransform({
                translate(x + puff.x * reach, cloud.y * size.height + puff.y * reach)
                scale(radius / DISC, radius * FLATNESS / DISC, Offset.Zero)
            }) {
                drawCircle(disc, DISC, Offset.Zero, alpha * puff.light)
            }
        }
    }
}

/**
 * Eight-pointed stars on a square grid, each a square over the same square turned by 45 degrees around a small ring:
 * the girih of Islamic tiling, in one path.
 */
private fun girih(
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

private const val TURN = 2 * PI.toFloat()
private const val DISC = 100f
private const val FLATNESS = 0.42f
private val Clouds =
    listOf(
        Cloud(x = 0.3f, y = 0.1f, reach = 0.24f, pace = 0.0055f),
        Cloud(x = 0.78f, y = 0.21f, reach = 0.3f, pace = 0.0038f),
        Cloud(x = 0.12f, y = 0.35f, reach = 0.2f, pace = 0.0068f),
        Cloud(x = 0.55f, y = 0.46f, reach = 0.27f, pace = 0.0046f),
    )

/** A long flat floor with a few rounds standing on it, inside the cloud's reach. */
private val Puffs =
    listOf(
        Puff(0f, 0.1f, 1f, 0.7f),
        Puff(-0.5f, 0.04f, 0.42f, 0.8f),
        Puff(-0.12f, -0.07f, 0.5f, 1f),
        Puff(0.34f, 0f, 0.44f, 0.9f),
        Puff(0.66f, 0.09f, 0.3f, 0.7f),
    )
private val PatternCell = 44.dp
private val OrnamentGround = Color(0xFF08211A)
private val OrnamentLight = Color(0xFF134636)
private val InkTop = Color(0xFF121418)
