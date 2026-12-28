package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntSize

/** The font of one page, opened from its [bytes] for this app's own drawing. It is let go of with this object. */
internal expect class PageFont(
    bytes: ByteArray,
) {
    /**
     * Writes [runs] on [canvas] at [size] pixels to the em.
     *
     * Every page font kerns its first glyph, U+FC41 (the page's first word), against the glyphs after it by up to a
     * third of an em, which drew the page's first two words over each other. Each glyph is a whole word with its
     * spacing built in, so the glyphs of a run stand side by side by their widths alone, without kerning. The run
     * is then stretched for its ink to reach from its left to its right, as the boxes of the words are their ink: a
     * letter may reach outside its own width, and the top of a kaf stood over the number of the ayah before it.
     */
    fun write(
        canvas: Canvas,
        size: Float,
        runs: List<TajweedRun>,
    )
}

/** The words of a page as [keepWords] keeps them until they are drawn. */
internal interface PageWords {
    fun draw(scope: DrawScope)

    fun release()
}

/**
 * What [write] puts on a canvas of the size [area], in the form that costs the screen of the platform the least. [write]
 * is called once, before this returns.
 */
internal expect fun keepWords(
    area: IntSize,
    write: (Canvas) -> Unit,
): PageWords
