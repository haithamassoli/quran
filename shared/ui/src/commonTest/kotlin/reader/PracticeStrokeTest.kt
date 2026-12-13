package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.geometry.Offset
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PracticeStrokeTest {
    private val page = page10Line3()
    private val geometry = PageGeometry.portrait(1080, 2340)
    private val row = page.lines[2].words

    private fun stroke(
        from: Offset,
        to: Offset,
    ): List<WordRef> =
        buildList {
            page.crossedWords(geometry, from, to) { add(it) }
        }

    @Test
    fun aFastSweepCatchesEveryWordInEitherDirection() {
        val right = Offset(1080f, 330f)
        val left = Offset(0f, 330f)
        assertEquals(row.map { it.word }, stroke(right, left))
        assertEquals(stroke(right, left), stroke(left, right))
    }

    @Test
    fun aDiagonalStrokeOnlyRevealsThePartInsideTheRow() {
        val hits = stroke(Offset(0f, 0f), Offset(1080f, 1080f))
        assertEquals(listOf(row[6].word), hits)
    }

    @Test
    fun aVerticalStrokeThroughTheMarkerDoesNotRevealTheAyah() {
        assertTrue(stroke(Offset(260f, 100f), Offset(260f, 600f)).isEmpty())
        assertEquals(listOf(row.first().word), stroke(Offset(960f, 600f), Offset(960f, 100f)))
    }
}
