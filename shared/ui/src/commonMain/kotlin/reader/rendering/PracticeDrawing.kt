package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordBox
import com.haithamassoli.aywabayan.ui.designsystem.components.markHighlight
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.reader.Memorization

/**
 * Clip each line independently: adjacent line images overlap vertically. A revealed run needs just one draw.
 *
 * Marks are a soft highlight behind the word, like a bookmarked ayah, so they read the same whether the word is
 * hidden or shown. A peeked word is drawn in the tint colour, a hidden one as a faint line.
 */
internal fun DrawScope.drawPractice(
    page: MushafPage,
    masks: PageLineMasks,
    geometry: PageGeometry,
    tint: ColorFilter,
    colors: AyahColors,
    practice: Memorization,
) {
    val size = IntSize(geometry.imageWidth, geometry.lineHeight)
    val current = page.number == practice.page
    val peekTint = textTint(colors.quranTint)
    if (current) drawMarks(page, geometry, colors, practice)
    for (line in page.lines) {
        val mask = masks[line.number] ?: continue
        val offset = IntOffset(0, geometry.lineTop(line.number))
        val words = line.words
        if (words.isEmpty()) {
            drawImage(mask, dstOffset = offset, dstSize = size, colorFilter = tint)
        } else {
            val baseline = geometry.rowTop(line.number) + geometry.rowPitch * UNDERLINE
            val guide = colors.quranText.copy(alpha = GUIDE_ALPHA)
            drawWords(words, size.width.toFloat(), practice.takeIf { current }) { left, right, kind ->
                when (kind) {
                    WordLook.HIDDEN -> {
                        drawLine(guide, Offset(left, baseline), Offset(right, baseline), 1.dp.toPx(), StrokeCap.Round)
                    }

                    else -> {
                        clipRect(left = left, right = right) {
                            val filter = if (kind == WordLook.PEEKED) peekTint else tint
                            drawImage(mask, dstOffset = offset, dstSize = size, colorFilter = filter)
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
    colors: AyahColors,
    practice: Memorization,
) {
    val width = geometry.imageWidth.toFloat()
    val inset = geometry.rowPitch * MARK_INSET
    val radius = CornerRadius(MARK_RADIUS.dp.toPx())
    for (line in page.lines) {
        val top = geometry.rowTop(line.number) + inset
        for (box in line.words) {
            val mark = practice.marks.color(box.word)
            val flagged = box.word in practice.recitation.flagged
            if (mark == null && !flagged) continue
            val (start, end) = box.inked(width, this)
            if (flagged) {
                val y = top + geometry.rowPitch - 2 * inset
                drawLine(colors.redText, Offset(start, y), Offset(end, y), 2.dp.toPx(), StrokeCap.Round)
            }
            if (mark != null) {
                drawRoundRect(
                    colors.markHighlight(mark),
                    topLeft = Offset(start, top),
                    size = Size(end - start, geometry.rowPitch - 2 * inset),
                    cornerRadius = radius,
                )
            }
        }
    }
}

private enum class WordLook { REVEALED, PEEKED, HIDDEN }

/** The word's own box, a pixel inside so that neighbouring guides and highlights stay apart. */
private fun WordBox.inked(
    width: Float,
    density: DrawScope,
): Pair<Float, Float> {
    val gap = with(density) { 1.dp.toPx() }
    return left * width + gap to right * width - gap
}

/**
 * Calls [draw] with the horizontal extent of each run of revealed words, of each peeked word (drawn in its
 * own colour) and of each hidden, unmarked word's guide. The run of revealed words shares the boundaries
 * between tap boxes, so a fully revealed ayah is drawn without seams.
 */
private inline fun DrawScope.drawWords(
    words: List<WordBox>,
    width: Float,
    practice: Memorization?,
    draw: (Float, Float, WordLook) -> Unit,
) {
    var runRight = -1f
    for ((index, box) in words.withIndex()) {
        val left = words.boundary(index + 1) * width
        val right = words.boundary(index) * width
        val peeked = practice?.peeking(box.word) == true || practice?.recitation?.current == box.word
        val shown = !peeked && practice?.visible(box.word) == true
        if (shown && runRight < 0) runRight = right
        if (runRight >= 0 && (!shown || index == words.lastIndex)) {
            draw(if (shown) left else right, runRight, WordLook.REVEALED)
            runRight = -1f
        }
        if (peeked) {
            draw(left, right, WordLook.PEEKED)
        } else if (!shown && practice?.marks?.color(box.word) == null) {
            val (start, end) = box.inked(width, this)
            draw(maxOf(left, start), minOf(right, end), WordLook.HIDDEN)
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

/** Share of the row left above and below a mark: the highlight covers the letters, not the whole row. */
private const val MARK_INSET = 0.14f
private const val MARK_RADIUS = 6
