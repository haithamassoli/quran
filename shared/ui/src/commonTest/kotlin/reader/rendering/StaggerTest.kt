package com.haithamassoli.aywabayan.ui.reader.rendering

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StaggerTest {
    @Test
    fun aSingleWordNeverWaits() = assertEquals(0, staggerMillis(0, 1))

    @Test
    fun wordsOfAShortAyahFollowEachOtherAtOnePace() =
        assertEquals(listOf(0, 45, 90, 135), List(4) { staggerMillis(it, 4) })

    @Test
    fun aWholePageTakesNoLongerThanALongAyah() {
        assertEquals(staggerMillis(39, 40), staggerMillis(149, 150))
        val waits = List(150) { staggerMillis(it, 150) }
        assertTrue(waits.zipWithNext().all { (a, b) -> a <= b })
    }
}
