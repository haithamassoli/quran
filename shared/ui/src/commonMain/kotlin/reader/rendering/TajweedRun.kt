package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.ui.reader.TajweedPage

/** One ayah's words on one line. Scaling the whole line would let words drift over the pack's markers. */
internal class TajweedRun(
    private val layout: TextLayoutResult,
    private val origin: Offset,
    private val stretch: Float,
) {
    fun draw(scope: DrawScope) =
        with(scope) {
            scale(stretch, 1f, pivot = origin) { drawText(layout, topLeft = origin) }
        }
}

internal fun Density.layoutTajweed(
    page: MushafPage?,
    tajweed: TajweedPage?,
    geometry: PageGeometry,
    measurer: PageTextMeasurer,
): List<List<TajweedRun>>? {
    if (page == null || tajweed == null) return null
    // Full lines of QCF 4 span about 16.25 em. Keep a common baseline and size even on short lines.
    val style =
        TextStyle(
            fontFamily = tajweed.font,
            fontSize = (geometry.lineTextWidth / 16.25f).toSp(),
            // Every page font kerns its first glyph, U+FC41 (the page's first word), against the glyphs after it
            // by up to a third of an em, which drew the page's first two words over each other. Each glyph is a
            // whole word with its spacing built in, so no pair needs kerning. The run is measured and drawn from
            // one layout, so its stretch follows. The tag stays unquoted: skiko (iOS) reads only a bare four-letter
            // tag and drops a CSS-quoted one silently, and Android reads both.
            fontFeatureSettings = "kern 0",
            textDirection = TextDirection.Content,
        )
    return page.lines.map { line ->
        val baseline = geometry.lineTop(line.number) + geometry.lineHeight * 0.63f
        val groups = line.words.groupBy { it.word.ayah }.values
        tajweed.lines[line.number - 1].zip(groups) { glyphs, words ->
            val layout = measurer.measureLine(glyphs, style)
            val left = words.minOf { it.left } * geometry.imageWidth
            val right = words.maxOf { it.right } * geometry.imageWidth
            TajweedRun(
                layout = layout,
                origin = Offset(left, baseline - layout.firstBaseline),
                stretch = (right - left) / layout.size.width.coerceAtLeast(1),
            )
        }
    }
}
