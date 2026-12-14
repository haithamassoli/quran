package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ListeningTest {
    @Test
    fun finishesAyahBeforeStopping() {
        val current = AyahKey(1, 6)
        assertEquals(ListeningStep(AyahKey(1, 7), true), listeningStep(current, 3, false, true))
        assertEquals(ListeningStep(AyahKey(1, 7), false), listeningStep(current, 3, true, false))
    }

    @Test
    fun resumesTheNextSurahUnlessStopping() {
        val last = AyahKey(1, 7)
        assertEquals(ListeningStep(AyahKey(2, 3), false), listeningStep(last, 3, false, false))
        assertEquals(ListeningStep(AyahKey(2, 1), false), listeningStep(last, 300, false, false))
        assertEquals(ListeningStep(AyahKey(1, 1), true), listeningStep(last, 3, true, false))
        assertEquals(ListeningStep(AyahKey(1, 1), true), listeningStep(last, 3, false, true))
        assertEquals(ListeningStep(AyahKey(114, 1), true), listeningStep(AyahKey(114, 6), 1, false, false))
    }

    @Test
    fun ammanSunsetShiftsWithTheSeason() {
        assertTrue(listeningSky("Asia/Amman", 180, 172, 18 * 60) in 3.0..4.0)
        assertTrue(listeningSky("Asia/Amman", 180, 355, 18 * 60) in 4.0..5.0)
    }

    @Test
    fun highLatitudesAndUnknownZonesKeepAllSevenColours() {
        for (zone in listOf("Arctic/Longyearbyen", "Pacific/Kiritimati", "Unknown")) {
            val phases = (0 until 1440).map { listeningSky(zone, 120, 172, it).toInt() }
            assertEquals((0..6).toSet(), phases.toSet())
        }
    }
}
