package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertEquals

internal class PageSwipesTest {
    @Test
    fun aSlowSwipeSettlesOnTheNearestPage() {
        assertEquals(5, settledPage(5.4f, velocity = 100f, FLICK))
        assertEquals(6, settledPage(5.6f, velocity = -100f, FLICK))
    }

    @Test
    fun aFlickTurnsItsWayHoweverShort() {
        assertEquals(6, settledPage(5.1f, velocity = 900f, FLICK))
        assertEquals(4, settledPage(4.9f, velocity = -900f, FLICK))
    }

    /** Swiped one way and flicked back: the page it came from, not the one before it. */
    @Test
    fun aFlickBackReturnsToThePage() {
        assertEquals(5, settledPage(5.6f, velocity = -900f, FLICK))
    }

    private companion object {
        const val FLICK = 400f
    }
}
