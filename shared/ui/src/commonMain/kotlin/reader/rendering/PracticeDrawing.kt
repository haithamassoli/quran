package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordBox
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.pack.drawLineMask

/**
 * Clip each line independently: adjacent line images overlap vertically. A revealed run needs just one draw.
 *
 * Marks are a soft highlight behind the word, like a bookmarked ayah, so they read the same whether the word is
 * hidden or shown. A peeked word is drawn in the tint colour, a hidden one as a faint line, or not at all with «إخفاء
 * الخطوط تحت الآيات». A word that is on its way in settles upwards onto its line, and its faint line fades as it does.
 */
internal fun DrawScope.drawPractice(
    page: MushafPage,
    masks: PageLineMasks,
    geometry: PageGeometry,
    tint: ColorFilter,
    colors: AyahColors,
    ink: PracticeInk,
    highlights: PracticeColors,
) {
    val size = IntSize(geometry.imageWidth, geometry.lineHeight)
    val peekTint = textTint(colors.quranTint)
    val guides = !ink.practice.options.hideGuides
    drawMarks(page, geometry, ink, highlights)
    for (line in page.lines) {
        if (masks.source(line.number) == null) continue
        val offset = IntOffset(0, geometry.lineTop(line.number))
        val words = line.words
        if (words.isEmpty()) {
            drawLineMask(masks, line.number, offset, size, tint, highlights.strengths.titles)
        } else {
            val baseline = geometry.rowTop(line.number) + geometry.rowPitch * UNDERLINE
            val guide = colors.quranText.copy(alpha = GUIDE_ALPHA)
            drawWords(
                words,
                size.width.toFloat(),
                ink,
                highlights.strengths,
                guided = { guides && highlights.marks[it] == null },
            ) { run ->
                if (run.hidden) {
                    val start = Offset(run.left, baseline)
                    val alpha = run.alpha * run.strength
                    drawLine(guide, start, Offset(run.right, baseline), 1.dp.toPx(), StrokeCap.Round, alpha = alpha)
                } else {
                    val filter =
                        when (run.tint) {
                            0f -> tint
                            1f -> peekTint
                            else -> textTint(lerp(colors.quranText, colors.quranTint, run.tint))
                        }
                    translate(top = (1f - run.alpha) * geometry.rowPitch * RISE) {
                        clipRect(left = run.left, right = run.right) {
                            drawLineMask(masks, line.number, offset, size, filter, run.alpha * run.strength)
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMarks(
    page: MushafPage,
    geometry: PageGeometry,
    ink: PracticeInk,
    highlights: PracticeColors,
) {
    val width = geometry.imageWidth.toFloat()
    val inset = geometry.rowPitch * MARK_INSET
    val radius = CornerRadius(MARK_RADIUS.dp.toPx())
    val provisional = ink.practice.recitation.provisional
    val dash = if (provisional.isEmpty()) null else PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
    for (line in page.lines) {
        val top = geometry.rowTop(line.number) + inset
        for (box in line.words) {
            val mark = highlights.marks[box.word]
            val flag = highlights.flags[box.word]
            if (mark == null && flag == null) continue
            val (start, end) = box.inked(width, this)
            if (flag != null) {
                val y = top + geometry.rowPitch - 2 * inset
                drawLine(
                    flag,
                    Offset(start, y),
                    Offset(end, y),
                    2.dp.toPx(),
                    StrokeCap.Round,
                    pathEffect = dash.takeIf { box.word in provisional },
                )
            }
            if (mark != null) {
                drawRoundRect(
                    mark.copy(alpha = mark.alpha * highlights.strengths[box.word.ayah]),
                    topLeft = Offset(start, top),
                    size = Size(end - start, geometry.rowPitch - 2 * inset),
                    cornerRadius = radius,
                )
            }
        }
    }
}

/**
 * A stretch of a line drawn in one go: letters in their [tint], or the guide of a [hidden] word. [alpha] is how far a
 * word has come or gone, [strength] how much of its ayah's ink shows.
 */
private class WordRun(
    val left: Float,
    val right: Float,
    val alpha: Float = 1f,
    val tint: Float = 0f,
    val hidden: Boolean = false,
    val strength: Float = 1f,
)

/** The word's own box, a pixel inside so that neighbouring guides and highlights stay apart. */
internal fun WordBox.inked(
    width: Float,
    density: DrawScope,
): Pair<Float, Float> {
    val gap = with(density) { 1.dp.toPx() }
    return left * width + gap to right * width - gap
}

/** A spring may go past both ends. */
private fun Animatable<Float, AnimationVector1D>?.share() = this?.value?.coerceIn(0f, 1f) ?: 0f

/**
 * Calls [draw] with each run of revealed words, each word that is tinted or fading, and the guide of each word that is
 * hidden and [guided]. The run of revealed words shares the boundaries between tap boxes, so a fully revealed ayah
 * is drawn without seams. It ends where the [strengths] of two ayahs differ.
 */
private inline fun DrawScope.drawWords(
    words: List<WordBox>,
    width: Float,
    ink: PracticeInk,
    strengths: AyahStrengths,
    guided: (WordRef) -> Boolean,
    draw: (WordRun) -> Unit,
) {
    var runRight = -1f
    var runStrength = 1f
    for ((index, box) in words.withIndex()) {
        val left = words.boundary(index + 1) * width
        val right = words.boundary(index) * width
        val paint = ink.words[box.word]
        val alpha = paint?.opacity.share()
        val tint = paint?.tint.share()
        val strength = strengths[box.word.ayah]
        val whole = tint == 0f && alpha == 1f
        if (runRight >= 0f && !(whole && strength == runStrength)) {
            draw(WordRun(right, runRight, strength = runStrength))
            runRight = -1f
        }
        if (whole) {
            if (runRight < 0f) runRight = right
            runStrength = strength
            if (index == words.lastIndex) draw(WordRun(left, runRight, strength = strength))
            continue
        }
        if (alpha > 0f) draw(WordRun(left, right, alpha, tint, strength = strength))
        if (alpha < 1f && guided(box.word)) {
            val (start, end) = box.inked(width, this)
            draw(WordRun(maxOf(left, start), minOf(right, end), 1f - alpha, hidden = true, strength = strength))
        }
    }
}

// Tap boxes can overlap or leave a gap. Share one edge so a full ayah is seamless.
private fun List<WordBox>.boundary(index: Int): Float =
    when (index) {
        0 -> 1f
        size -> 0f
        else -> (this[index - 1].left + this[index].right) / 2
    }

private const val UNDERLINE = 0.83f
private const val GUIDE_ALPHA = 0.24f

/** Share of a row that a word rises while it fades in: felt more than seen. */
private const val RISE = 0.07f

/** Share of the row left above and below a mark: the highlight covers the letters, not the whole row. */
private const val MARK_INSET = 0.14f
private const val MARK_RADIUS = 6
