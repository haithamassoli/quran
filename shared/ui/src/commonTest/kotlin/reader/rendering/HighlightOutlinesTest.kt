package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.mushaf.AyahSegment
import kotlin.test.Test
import kotlin.test.assertEquals

/** The rows the rounded highlight outlines are built from, on the Galaxy S23 geometry of [PageGeometryTest]. */
internal class HighlightOutlinesTest {
    private val s23 = PageGeometry.portrait(width = 1080, height = 2340)

    @Test
    fun segmentsThatMeetOnALineBecomeOneRow() {
        // Two ayahs meeting at 0.5 of the line: the rounding of their edges must not leave a pixel between them.
        val rows =
            s23.highlightRows(
                listOf(
                    AyahSegment(line = 3, left = 0.5f, right = 1f),
                    AyahSegment(line = 3, left = 0.2f, right = 0.4999f),
                ),
            )
        assertEquals(listOf(IntRect(left = 216, top = 280, right = 1080, bottom = 409)), rows)
    }

    @Test
    fun segmentsApartOnALineStaySeparate() {
        val rows =
            s23.highlightRows(
                listOf(
                    AyahSegment(line = 3, left = 0.6f, right = 1f),
                    AyahSegment(line = 3, left = 0f, right = 0.3f),
                ),
            )
        assertEquals(2, rows.size)
    }

    @Test
    fun linesKeepTheirOwnRowsThatTileThePage() {
        val rows =
            s23.highlightRows(
                listOf(
                    AyahSegment(line = 3, left = 0f, right = 0.4f),
                    AyahSegment(line = 4, left = 0f, right = 1f),
                ),
            )
        assertEquals(2, rows.size)
        assertEquals(rows[0].bottom, rows[1].top)
    }

    @Test
    fun cornersAreRoundedByTheRadius() {
        val square = listOf(Offset(0f, 0f), Offset(100f, 0f), Offset(100f, 100f), Offset(0f, 100f))
        val corners = roundedCorners(square, radius = 20f)
        assertEquals(RoundedCorner(Offset(0f, 20f), Offset(0f, 0f), Offset(20f, 0f)), corners[0])
        assertEquals(RoundedCorner(Offset(80f, 0f), Offset(100f, 0f), Offset(100f, 20f)), corners[1])
        assertEquals(4, corners.size)
    }

    @Test
    fun aShortSideIsRoundedByHalfItsLength() {
        // A 10 px high strip takes no more than a 5 px corner on its short sides, however large the radius.
        val strip = listOf(Offset(0f, 0f), Offset(100f, 0f), Offset(100f, 10f), Offset(0f, 10f))
        val corner = roundedCorners(strip, radius = 20f)[0]
        assertEquals(RoundedCorner(Offset(0f, 5f), Offset(0f, 0f), Offset(20f, 0f)), corner)
    }
}
