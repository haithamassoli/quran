package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlaceInPageTest {
    @Test
    fun aWindowDraggedNarrowerAndWideAgainEndsOnTheSameLine() {
        val place = PlaceInPage(height = 2664)
        var offset = 1450
        val widths = (718 downTo 420 step 2) + (422..720 step 2)
        widths.forEach { width -> offset = place.resized(49, offset, (width * 2 * 1.85f).toInt()) ?: offset }
        assertEquals(1450, offset)
    }

    @Test
    fun aPlaceTheReaderScrolledToIsCountedAnew() {
        val place = PlaceInPage(height = 1000)
        assertEquals(250, place.resized(49, 500, 500))
        // Scrolled on to another line before the window grew again.
        assertEquals(200, place.resized(49, 100, 1000))
        assertEquals(100, place.resized(50, 200, 500), "another page at the same offset")
    }

    @Test
    fun theFirstLayoutKeepsTheOffsetUnlessThePagesHadAnotherHeight() {
        assertNull(PlaceInPage().resized(49, 600, 1332))
        assertNull(PlaceInPage(height = 1332).resized(49, 600, 1332))
        assertEquals(300, PlaceInPage(height = 1332).resized(49, 600, 666))
    }
}
