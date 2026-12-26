package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The shapes of the widgets, for their pictures in the gallery. The widgets themselves draw them with what a launcher
 * takes: bitmaps on Android (`widgets/WidgetDrawing.kt`), shapes on iOS (`WidgetDesign.swift`), with these measures.
 */

/** The cookie behind the widgets' icons: a circle with eight soft lobes, as the rub' mark has points. */
internal val WidgetCookie: Shape = cookie(LOBE)

/** A circle whose eight lobes are [depth] deep, in parts of its radius; none at 0. */
internal fun cookie(depth: Float): Shape =
    GenericShape { size, _ ->
        addPath(
            curve(STEPS) {
                val angle = TURN * it
                val radius = size.minDimension / 2 * (1 - depth + depth * cos(LOBES * angle))
                Offset(size.width / 2 + radius * sin(angle), size.height / 2 - radius * cos(angle))
            },
        )
        close()
    }

/** A ring [fraction] of the way round, clockwise from the top: a wave as far as it went, a gap, a plain track. */
@Composable
internal fun WidgetRing(
    fraction: Float,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier.drawWithCache {
            val side = size.minDimension
            val done = fraction.coerceIn(0f, 1f)
            val gap = if (done > 0f && done < 1f) RING_GAP else 0f
            val left = TURN * (1 - done) - 2 * gap
            val wave = if (done > 0f) arc(size, 0f, TURN * done, RING_WAVE) else null
            val track = if (left > 0f) arc(size, TURN * done + gap, left, 0f) else null
            val stroke = Stroke(side * RING_STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                track?.let { drawPath(it, palette.track, style = stroke) }
                wave?.let { drawPath(it, palette.accent, style = stroke) }
            }
        },
    )
}

private fun arc(
    size: Size,
    start: Float,
    sweep: Float,
    wave: Float,
): Path =
    curve((STEPS * sweep / TURN).roundToInt().coerceAtLeast(2)) {
        val angle = start + sweep * it
        // A whole number of waves: a full ring meets itself.
        val radius = (RING_RADIUS + wave * cos(RING_WAVES * angle)) * size.minDimension
        Offset(size.width / 2 + radius * sin(angle), size.height / 2 - radius * cos(angle))
    }

/** A round of the tasbih, its first [done] beads filled, clockwise from the top. */
@Composable
internal fun WidgetBeads(
    done: Int,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier.drawWithCache {
            val side = min(size.width, size.height)
            onDrawBehind {
                repeat(BEADS) {
                    val angle = TURN * it / BEADS
                    drawCircle(
                        if (it < done) palette.accent else palette.track,
                        side * BEAD_RADIUS,
                        center + Offset(sin(angle), -cos(angle)) * (side * BEADS_RADIUS),
                    )
                }
            }
        },
    )
}

/** How far into the surah the voice is, from the right. */
@Composable
internal fun WidgetLine(
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier.drawWithCache {
            val thick = size.height * LINE_STROKE
            val middle = size.height / 2
            val right = size.width - thick / 2
            val end = (size.width - thick) * fraction
            val wave = (size.height - thick) / 2
            val line =
                curve(STEPS) {
                    val along = end * it
                    Offset(right - along, middle + wave * sin(TURN * along / (size.height * LINE_WAVE)))
                }
            val stroke = Stroke(thick, cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                drawPath(line, Color.White, style = stroke)
                drawLine(
                    Color.White.copy(alpha = TRACK_ALPHA),
                    Offset(right - end - 2 * thick, middle),
                    Offset(thick / 2, middle),
                    thick,
                    StrokeCap.Round,
                )
            }
        },
    )
}

private fun curve(
    steps: Int,
    point: (Float) -> Offset,
) = Path().apply {
    for (step in 0..steps) {
        val (x, y) = point(step.toFloat() / steps)
        if (step == 0) moveTo(x, y) else lineTo(x, y)
    }
}

private const val TURN = (2 * PI).toFloat()
private const val STEPS = 240
private const val LOBES = 8
internal const val LOBE = 0.07f

// In parts of the side.
private const val RING_STROKE = 0.08f
private const val RING_RADIUS = 0.43f
private const val RING_WAVE = 0.024f
private const val RING_WAVES = 10

/** In radians. The round ends of both strokes reach into the gap, so it is wider than it looks. */
private const val RING_GAP = 0.26f
private const val BEADS = 33
private const val BEADS_RADIUS = 53f / 120
private const val BEAD_RADIUS = 3.4f / 120

// In parts of the height.
private const val LINE_STROKE = 0.4f
private const val LINE_WAVE = 2.6f
private const val TRACK_ALPHA = 0.31f
