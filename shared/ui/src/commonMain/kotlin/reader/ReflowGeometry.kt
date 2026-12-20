package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit

// Where things lie in the laid-out text of the reading zoom ([ReflowPageView]): the boxes of an ayah's tint, and what
// a tap or a long press reaches.

/**
 * The ayah's tint, one box a line, each as tall as its line. Where the ayah goes on to the next line its box reaches
 * the line's end, the left edge: a justified line spreads its words to the edge, and the box of the last word alone
 * may stop short of it.
 */
internal fun TextLayoutResult.ayahBoxes(ayah: ReflowAyah): List<Rect> {
    val first = getLineForOffset(ayah.start)
    val last = getLineForOffset((ayah.end - 1).coerceAtLeast(ayah.start))
    return (first..last).mapNotNull { line ->
        val from = maxOf(ayah.start, getLineStart(line))
        val to = minOf(ayah.end, getLineEnd(line, visibleEnd = true))
        if (from >= to) return@mapNotNull null
        val ink = getPathForRange(from, to).getBounds()
        Rect(
            left = if (line < last) minOf(ink.left, getLineLeft(line)) else ink.left,
            top = getLineTop(line),
            right = if (line > first) maxOf(ink.right, getLineRight(line)) else ink.right,
            bottom = getLineBottom(line),
        )
    }
}

/** The ayah whose number lies at [at], or about a finger's width around it where no word stands in the way. */
internal fun ReflowBlock.Text.markerAt(
    layout: TextLayoutResult,
    at: Offset,
    slop: Float,
): AyahKey? {
    if (wordAt(layout, at) != null) return null
    return ayahs
        .firstOrNull { ayah ->
            ayah.numberStart < ayah.end && layout.boundsOf(ayah.numberStart, ayah.end).inflate(slop).contains(at)
        }?.key
}

/** What a long press at [at] opens: the word there, else the ayah whose text is there; nothing off the text. */
internal fun ReflowBlock.Text.hitAt(
    layout: TextLayoutResult,
    at: Offset,
): PageHit? {
    val word = wordAt(layout, at)
    return if (word != null) PageHit.Word(word.word) else ayahAt(layout, at)?.let { PageHit.Ayah(it) }
}

/** The ayah whose text is at [at]; nothing beside the lines, where a justified line ends short. */
private fun ReflowBlock.Text.ayahAt(
    layout: TextLayoutResult,
    at: Offset,
): AyahKey? {
    val line = layout.getLineForVerticalPosition(at.y)
    val onText =
        at.y in 0f..layout.size.height.toFloat() && at.x in layout.getLineLeft(line)..layout.getLineRight(line)
    val offset = layout.getOffsetForPosition(at)
    return ayahs.firstOrNull { offset >= it.start && offset <= it.end }?.key?.takeIf { onText }
}

private fun ReflowBlock.Text.wordAt(
    layout: TextLayoutResult,
    at: Offset,
): ReflowWord? = words.firstOrNull { layout.boundsOf(it.start, it.end).contains(at) }

private fun TextLayoutResult.boundsOf(
    start: Int,
    end: Int,
): Rect = getPathForRange(start, end).getBounds()
