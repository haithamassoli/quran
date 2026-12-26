package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.traceSection

// How the annotated text draws its highlights: rounded boxes about the height of the letters, one per line, measured
// once per layout and faded in and out as the annotations change.

/** Draws [layout]'s highlights behind the text, and over them the [flash]: a range and its tint's alpha now. */
internal fun Modifier.highlightsBehind(
    layout: ChunkLayout,
    fade: HighlightFade,
    fontSize: TextUnit,
    selection: Color,
    tint: Color,
    flash: () -> Pair<Pair<Int, Int>, Float>?,
): Modifier =
    drawBehind {
        val result = layout.layout ?: return@drawBehind
        val font = fontSize.toPx()
        layout.drawHighlights(this, result, fade, font, selection, tint)
        val (range, alpha) = flash() ?: return@drawBehind
        layout.boxes(result, range, font, this).forEach { box ->
            drawRoundRect(tint.copy(alpha = alpha), box.topLeft, box.size, corner(this))
        }
    }

/** The highlights a chunk draws now, and those it drew before, fading out as [progress] runs to 1. */
internal class HighlightFade(
    val current: List<Highlight>,
    val previous: List<Highlight>,
    val progress: Animatable<Float, *>,
)

/**
 * The fade of a chunk's [highlights]. Most chunks never have one: they get no effect, which would start a coroutine
 * for each chunk a fling brings on screen.
 */
@Composable
internal fun rememberHighlightFade(highlights: List<Highlight>): HighlightFade {
    val progress = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(highlights) }
    var previous by remember { mutableStateOf(emptyList<Highlight>()) }
    if (highlights.isNotEmpty() || shown.isNotEmpty() || previous.isNotEmpty()) {
        val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        LaunchedEffect(highlights) {
            if (highlights == shown) return@LaunchedEffect
            previous = shown
            shown = highlights
            progress.snapTo(0f)
            progress.animateTo(1f, spec)
            previous = emptyList()
        }
    }
    return HighlightFade(shown, previous, progress)
}

/**
 * The last layout of a chunk, and the boxes of its highlights in that layout, kept until the layout changes. While
 * remembered, it is in [registry] under [key], where the annotator looks a passage up on screen.
 */
internal class ChunkLayout(
    private val registry: MutableMap<Pair<EntryKey, Int>, ChunkLayout>,
    private val key: Pair<EntryKey, Int>,
) : RememberObserver {
    var layout: TextLayoutResult? = null
        private set

    /** Where the chunk's segments are in the text it lays out. */
    var offsets: ChunkOffsets? = null

    fun update(result: TextLayoutResult) {
        layout = result
    }

    /**
     * The display offset where [segment] starts in this chunk's text, as the chunk maps it: quotations spelled for the
     * Hafs font and note markers move it. `null` when the chunk shows none of the segment.
     */
    fun offsetOf(segment: Int): Int? = offsets?.range(segment, segment)?.first

    /** How far below the chunk's top the line of [segment] starts; `null` before a layout, or when none of it shows. */
    fun topOf(segment: Int): Float? {
        val result = layout ?: return null
        return offsetOf(segment)?.let { offset ->
            result.getLineTop(result.getLineForOffset(offset.coerceAtMost(result.layoutInput.text.length)))
        }
    }

    override fun onRemembered() {
        registry[key] = this
    }

    override fun onForgotten() {
        if (registry[key] === this) registry.remove(key)
    }

    override fun onAbandoned() = Unit

    private var boxesOf: TextLayoutResult? = null
    private val boxes = HashMap<Pair<Int, Int>, List<Rect>>()

    /**
     * One rounded box per line of display offsets [range] in [layout]: about the height of the letters, not the
     * whole tall line, so the lines' boxes do not touch.
     */
    fun boxes(
        layout: TextLayoutResult,
        range: Pair<Int, Int>,
        font: Float,
        density: DrawScope,
    ): List<Rect> {
        if (boxesOf !== layout) {
            boxes.clear()
            boxesOf = layout
        }
        return boxes.getOrPut(range) {
            traceSection("highlightBoxes") { lineBoxes(layout, range.first, range.second, font, density) }
        }
    }

    fun drawHighlights(
        scope: DrawScope,
        layout: TextLayoutResult,
        fade: HighlightFade,
        font: Float,
        selection: Color,
        outline: Color,
    ) {
        val progress = fade.progress.value
        val stroke = Stroke(width = with(scope) { 2.dp.toPx() })
        for (highlight in fade.previous.filterNot { it in fade.current }) {
            draw(scope, layout, highlight, font, 1f - progress, selection, outline, stroke)
        }
        for (highlight in fade.current) {
            val alpha = if (highlight in fade.previous || (fade.previous.isEmpty() && progress >= 1f)) 1f else progress
            draw(scope, layout, highlight, font, alpha, selection, outline, stroke)
        }
    }

    private fun draw(
        scope: DrawScope,
        layout: TextLayoutResult,
        highlight: Highlight,
        font: Float,
        alpha: Float,
        selection: Color,
        outline: Color,
        stroke: Stroke,
    ) {
        val fill = highlight.color ?: selection.takeIf { highlight.outlined } ?: return
        boxes(layout, highlight.start to highlight.end, font, scope).forEach { box ->
            scope.drawRoundRect(fill, box.topLeft, box.size, corner(scope), alpha = alpha)
            if (highlight.outlined) scope.drawRoundRect(outline, box.topLeft, box.size, corner(scope), stroke, alpha)
        }
    }
}

private fun lineBoxes(
    layout: TextLayoutResult,
    start: Int,
    end: Int,
    font: Float,
    density: DrawScope,
): List<Rect> {
    val length = layout.layoutInput.text.length
    val from = start.coerceIn(0, length)
    val to = end.coerceIn(from, length)
    if (from == to) return emptyList()
    val padding = with(density) { 2.dp.toPx() }
    return (layout.getLineForOffset(from)..layout.getLineForOffset(to - 1)).mapNotNull { line ->
        val lineStart = maxOf(from, layout.getLineStart(line))
        val lineEnd = minOf(to, layout.getLineEnd(line, visibleEnd = true))
        val bounds = if (lineStart < lineEnd) layout.getPathForRange(lineStart, lineEnd).getBounds() else null
        // Arabic letters stand about an em above the baseline with their marks, and dip half an em below it.
        val baseline = layout.getLineBaseline(line)
        bounds?.takeIf { it.width > 0f }?.let {
            Rect(
                it.left - padding,
                baseline - font * ASCENT - padding,
                it.right + padding,
                baseline + font * DESCENT + padding,
            )
        }
    }
}

private fun corner(density: DrawScope): CornerRadius = with(density) { CornerRadius(6.dp.toPx()) }

private const val ASCENT = 1.05f
private const val DESCENT = 0.5f
