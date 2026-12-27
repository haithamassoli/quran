package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.ui.designsystem.traceSection

/**
 * The coloured words of [page], whose [glyphs] by line and ayah are in its own [font], made for the image area of a
 * [geometry]. Takes a while to make.
 *
 * Compose keeps every font it was given. Drawn as its text, the words left all that was made of their glyphs in memory
 * for a hundred pages and more, about 3 MB a page on iOS. What is kept here goes with the page.
 */
internal class TajweedPicture(
    private val page: MushafPage,
    private val glyphs: List<List<String>>,
    private val font: PageFont,
    geometry: PageGeometry,
) {
    val area = geometry.imageArea
    private val lines = page.lines.map { it.number }.filterTo(mutableSetOf()) { glyphs[it - 1].isNotEmpty() }
    private val words = traceSection("paintTajweed") { keepWords(area) { it.write(geometry) } }

    /** Whether the words of 1-based [line] are here. The pack's art stays on the lines that have none. */
    fun covers(line: Int): Boolean = line in lines

    /**
     * Draws the words over the image area of [geometry]. At another size than they were made for they are written anew,
     * each at its place, until the page has some for that size: no part of what was made for one size can be moved for
     * the other, as a letter may reach below the top of the line under it.
     */
    fun draw(
        scope: DrawScope,
        geometry: PageGeometry,
    ) {
        if (area == geometry.imageArea) words.draw(scope) else scope.drawIntoCanvas { it.write(geometry) }
    }

    /** At once, for words that nobody was given: the screen may still draw those of a page that is gone. */
    fun release() = words.release()

    private fun Canvas.write(geometry: PageGeometry) {
        // Full lines of QCF 4 span about 16.25 em. Keep a common baseline and size even on short lines.
        font.write(this, size = geometry.lineTextWidth / 16.25f, tajweedRuns(page, glyphs, geometry))
    }
}

/** One ayah's words on one line. Scaling the whole line would let words drift over the pack's markers. */
internal class TajweedRun(
    val glyphs: String,
    val left: Float,
    val right: Float,
    val baseline: Float,
)

/** Where the words of [page] stand in the image area of [geometry]. */
internal fun tajweedRuns(
    page: MushafPage,
    glyphs: List<List<String>>,
    geometry: PageGeometry,
): List<TajweedRun> =
    page.lines.flatMap { line ->
        val groups = line.words.groupBy { it.word.ayah }.values
        glyphs[line.number - 1].zip(groups) { run, words ->
            TajweedRun(
                glyphs = run,
                left = geometry.imageWidth * words.minOf { it.left },
                right = geometry.imageWidth * words.maxOf { it.right },
                baseline = geometry.lineTop(line.number) + geometry.lineHeight * 0.63f,
            )
        }
    }
