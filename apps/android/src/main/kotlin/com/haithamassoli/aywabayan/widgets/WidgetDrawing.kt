package com.haithamassoli.aywabayan.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.Size
import androidx.core.graphics.createBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The progress of the widgets in the shapes of Material 3 Expressive, which a launcher's own ProgressBar cannot draw:
 * a wave as far as it went, a gap and a plain track after it.
 *
 * Every picture is a mask with no colour of its own. The layouts tint it with a colour resource, so a launcher that
 * turns to night mode, or takes the colours of a new wallpaper, recolours it without the app. One byte a pixel also
 * keeps the largest around 130 KB, far below what a widget may hold.
 */
internal object WidgetDrawing {
    /** A ring and what is left of it, apart because each has its own colour. */
    class Ring(
        val done: Bitmap,
        val track: Bitmap,
    )

    /** The first [done] beads of a round of the tasbih, over the whole round of `widget_beads.xml`. */
    fun beads(done: Int): Bitmap =
        mask(Size(PIXELS, PIXELS)) { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val center = PIXELS / 2f
            repeat(done.coerceIn(0, BEADS)) {
                val angle = TURN * it / BEADS
                canvas.drawCircle(
                    center + BEADS_RADIUS * PIXELS * sin(angle),
                    center - BEADS_RADIUS * PIXELS * cos(angle),
                    BEAD_RADIUS * PIXELS,
                    paint,
                )
            }
        }

    /** A ring [fraction] of the way round, clockwise from the top. */
    fun ring(fraction: Float): Ring {
        val done = fraction.coerceIn(0f, 1f)
        val size = Size(PIXELS, PIXELS)
        // The round ends of both strokes reach into the gap, so it is wider than it looks.
        val gap = if (done > 0f && done < 1f) RING_GAP else 0f
        return Ring(
            done =
                mask(size) {
                    if (done >
                        0f
                    ) {
                        it.drawPath(arc(0f, TURN * done, RING_WAVE), stroke(RING_STROKE * PIXELS))
                    }
                },
            track =
                mask(size) {
                    val left = TURN * (1 - done) - 2 * gap
                    if (left > 0f) it.drawPath(arc(TURN * done + gap, left, 0f), stroke(RING_STROKE * PIXELS))
                },
        )
    }

    private fun arc(
        start: Float,
        sweep: Float,
        wave: Float,
    ): Path {
        val center = PIXELS / 2f
        val steps = (STEPS * sweep / TURN).roundToInt().coerceAtLeast(2)
        return curve(steps) {
            val angle = start + sweep * it
            // A whole number of waves: a full ring meets itself.
            val radius = (RING_RADIUS + wave * cos(RING_WAVES * angle)) * PIXELS
            center + radius * sin(angle) to center - radius * cos(angle)
        }
    }

    /**
     * How far into the surah the voice is, from the right. The wave lies flat while the voice is off ([moving] false),
     * as Material's does when a player is paused.
     */
    fun line(
        fraction: Float,
        moving: Boolean,
        size: Size,
    ): Bitmap =
        mask(size) { canvas ->
            val thick = size.height * LINE_STROKE
            val paint = stroke(thick)
            val middle = size.height / 2f
            val right = size.width - thick / 2
            val length = size.width - thick
            val end = length * fraction.coerceIn(0f, 1f)
            if (end > 0f) {
                val wave = if (moving) (size.height - thick) / 2 - 1 else 0f
                val steps = (end / LINE_STEP).roundToInt().coerceAtLeast(2)
                canvas.drawPath(
                    curve(steps) {
                        val along = end * it
                        right - along to middle + wave * sin(TURN * along / (size.height * LINE_WAVE))
                    },
                    paint,
                )
            }
            val rest = if (end > 0f) end + 2 * thick else 0f
            if (rest < length) {
                paint.alpha = TRACK_ALPHA
                canvas.drawLine(right - rest, middle, right - length, middle, paint)
            }
        }

    private fun curve(
        steps: Int,
        point: (Float) -> Pair<Float, Float>,
    ) = Path().apply {
        for (step in 0..steps) {
            val (x, y) = point(step.toFloat() / steps)
            if (step == 0) moveTo(x, y) else lineTo(x, y)
        }
    }

    private fun stroke(width: Float) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

    private fun mask(
        size: Size,
        draw: (Canvas) -> Unit,
    ): Bitmap = createBitmap(size.width, size.height, Bitmap.Config.ALPHA_8).also { draw(Canvas(it)) }

    private const val TURN = (2 * PI).toFloat()

    /** The side of a square picture: a ring about 130dp across on a common phone. */
    private const val PIXELS = 360
    private const val STEPS = 240

    /** As `widget_beads.xml` has them, in parts of the side. */
    private const val BEADS = 33
    private const val BEADS_RADIUS = 53f / 120
    private const val BEAD_RADIUS = 3.4f / 120

    private const val RING_STROKE = 0.08f
    private const val RING_RADIUS = 0.43f
    private const val RING_WAVE = 0.024f
    private const val RING_WAVES = 10
    private const val RING_GAP = 0.26f

    /** In parts of the height, but for the step, in pixels. */
    private const val LINE_STROKE = 0.4f
    private const val LINE_WAVE = 2.6f
    private const val LINE_STEP = 3f
    private const val TRACK_ALPHA = 80
}

/**
 * The size of a text inside a ring [side] dp across, in dp: it has to fit the circle, so it does not grow with the
 * reader's text size.
 */
internal fun ringText(
    side: Int,
    text: String,
): Float = min(side * LARGEST_IN_RING, side * WIDTH_IN_RING / text.length.coerceAtLeast(1))

private const val LARGEST_IN_RING = 0.32f
private const val WIDTH_IN_RING = 0.95f
