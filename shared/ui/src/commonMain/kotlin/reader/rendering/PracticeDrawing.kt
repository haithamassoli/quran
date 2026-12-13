package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordBox
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.reader.Memorization
import com.haithamassoli.aywabayan.ui.reader.markTint

/** Clip each line independently: adjacent line images overlap vertically. A revealed run needs just one draw. */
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
    for (line in page.lines) {
        val mask = masks[line.number] ?: continue
        val offset = IntOffset(0, geometry.lineTop(line.number))
        val words = line.words
        if (words.isEmpty()) {
            drawImage(mask, dstOffset = offset, dstSize = size, colorFilter = tint)
        } else {
            val baseline = geometry.rowTop(line.number) + geometry.rowPitch * UNDERLINE
            drawWords(words, size.width.toFloat(), baseline, colors, practice.takeIf { current }) { left, right ->
                clipRect(left = left, right = right) {
                    drawImage(mask, dstOffset = offset, dstSize = size, colorFilter = tint)
                }
            }
        }
    }
}

private inline fun DrawScope.drawWords(
    words: List<WordBox>,
    width: Float,
    baseline: Float,
    colors: AyahColors,
    practice: Memorization?,
    reveal: (Float, Float) -> Unit,
) {
    var runRight = -1f
    for ((index, box) in words.withIndex()) {
        val left = words.boundary(index + 1) * width
        val right = words.boundary(index) * width
        val visible = practice?.visible(box.word) == true
        val mark = practice?.markColor(box.word)
        if (visible && runRight < 0) runRight = right
        if (runRight >= 0 && (!visible || index == words.lastIndex)) {
            reveal(if (visible) left else right, runRight)
            runRight = -1f
        }
        if (!visible || mark != null) {
            val start = maxOf(left, box.left * width) + 1.dp.toPx()
            val end = minOf(right, box.right * width) - 1.dp.toPx()
            drawLine(
                if (mark != null) colors.markTint(mark) else colors.quranText.copy(alpha = GUIDE_ALPHA),
                Offset(start, baseline),
                Offset(end, baseline),
                if (mark != null) 3.dp.toPx() else 1.dp.toPx(),
                StrokeCap.Round,
            )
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
