package com.haithamassoli.aywabayan.ui.reader.rendering

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StaggerTest {
    @Test
    fun aSingleWordNeverWaits() = assertEquals(0, staggerMillis(0, 1))

    // The pace itself is a tuning value; what matters is that it is even and the same for every short ayah, so
    // only a long one is squeezed into the sweep.
    @Test
    fun wordsOfAShortAyahFollowEachOtherAtOnePace() {
        val pace = staggerMillis(1, 4)
        assertTrue(pace > 0)
        assertEquals(List(4) { it * pace }, List(4) { staggerMillis(it, 4) })
        assertEquals(List(8) { it * pace }, List(8) { staggerMillis(it, 8) })
    }

    @Test
    fun aWholePageTakesNoLongerThanALongAyah() {
        assertEquals(staggerMillis(39, 40), staggerMillis(149, 150))
        val waits = List(150) { staggerMillis(it, 150) }
        assertTrue(waits.zipWithNext().all { (a, b) -> a <= b })
    }
}
