package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.AyahMarker
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlin.test.Test
import kotlin.test.assertEquals

internal class AyahNumberNodesTest {
    @Test
    fun eachNumberSitsOnItsDrawnFrameInThePagesContent() {
        // The S23 page: the image area starts at y = 176, and 2:62's frame is (242, 308)-(296, 380) inside it.
        val geometry = PageGeometry.portrait(width = 1080, height = 2340)
        val places = page10Line3().ayahNumberPlaces(geometry)
        assertEquals(listOf(AyahNumberPlace(AyahKey(2, 62), IntRect(242, 484, 296, 556))), places)
    }

    @Test
    fun aFacingPageMovesTheNumbersWithItsImageArea() {
        val geometry =
            PageGeometry.facing(width = 1170, height = 1080, isRightPage = false, gutter = 24, outerMargin = 48)
        val frame = geometry.markerRect(page10Line3().markers.single())
        val place = page10Line3().ayahNumberPlaces(geometry).single()
        assertEquals(frame.translate(geometry.imageLeft, geometry.imageTop), place.frame)
        assertEquals(geometry.imageLeft + frame.left, place.frame.left)
    }

    @Test
    fun theNumbersFollowTheQuranNotThePage() {
        // Two numbers on one line, listed out of order: a screen reader still meets 2:62 first.
        val page =
            page10Line3().copy(
                markers =
                    listOf(
                        AyahMarker(AyahKey(2, 63), line = 3, centerX = 0.1f, centerY = 0.5f),
                        AyahMarker(AyahKey(2, 62), line = 3, centerX = 0.25f, centerY = 0.5f),
                    ),
            )
        val geometry = PageGeometry.portrait(width = 1080, height = 2340)
        assertEquals(listOf(AyahKey(2, 62), AyahKey(2, 63)), page.ayahNumberPlaces(geometry).map { it.ayah })
    }
}
