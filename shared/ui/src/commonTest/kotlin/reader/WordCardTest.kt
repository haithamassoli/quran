package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals

/** The word card's place: its popup includes the margin, so it may reach the window's edges but never pass them. */
class WordCardTest {
    private val window = IntSize(360, 800)
    private val page = IntRect(0, 0, 360, 800)

    private fun place(
        word: IntRect,
        card: IntSize,
    ) = NextToWord(word).calculatePosition(page, window, LayoutDirection.Rtl, card)

    @Test
    fun aCardAsWideAsTheWindowStaysInsideIt() {
        val position = place(IntRect(300, 400, 340, 430), IntSize(360, 300))
        assertEquals(IntOffset(0, 100), position)
    }

    @Test
    fun aNarrowCardIsCentredOverTheWordUntilItMeetsAnEdge() {
        assertEquals(100, place(IntRect(180, 400, 220, 430), IntSize(200, 300)).x)
        assertEquals(160, place(IntRect(330, 400, 350, 430), IntSize(200, 300)).x)
        assertEquals(0, place(IntRect(0, 400, 20, 430), IntSize(200, 300)).x)
    }

    @Test
    fun theCardGoesBelowAWordNearTheTopAndStaysOnScreenWhenTall() {
        assertEquals(130, place(IntRect(100, 100, 140, 130), IntSize(300, 300)).y)
        // Taller than the room on either side: over the page, inside the window.
        assertEquals(0, place(IntRect(100, 100, 140, 130), IntSize(300, 800)).y)
    }
}
