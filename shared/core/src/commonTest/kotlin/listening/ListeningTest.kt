package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.Reciters
import kotlin.random.Random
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
    fun aDrawChangesOnlyWhatIsShuffledAndNeverRepeatsWhatWasJustHeard() {
        val random = Random(0)
        val heard = SurahInVoice(114, Reciters.all.first())
        repeat(500) {
            val surah = ListeningShuffle.SURAH.after(heard, random)
            assertTrue(surah.surah in 1..113 && surah.reciter == heard.reciter)
            val reciter = ListeningShuffle.RECITER.after(heard, random)
            assertTrue(reciter.surah == 114 && reciter.reciter != heard.reciter)
            val both = ListeningShuffle.ALL.after(heard, random)
            assertTrue(both.surah in 1..113 && both.reciter != heard.reciter)
        }
        // The end of the mushaf stops the recitation in order only.
        val last = AyahKey(114, 6)
        val next = ListeningShuffle.OFF.after(heard)
        assertTrue(listeningStep(last, 1, false, false, next.surah).stop)
        assertEquals(ListeningStep(AyahKey(3, 9), false), listeningStep(last, 9, false, false, 3))
        assertEquals(ListeningStep(AyahKey(114, 1), true), listeningStep(last, 9, true, false, 3))
    }

    @Test
    fun aDrawnVoiceKeepsTheRiwaya() {
        val random = Random(0)
        // Qalun counts the ayahs as Warsh does, and Shu'bah as Hafs.
        for (id in listOf("husary", "husary-warsh", "husary-qalun", "ahmad-deeban-shubah")) {
            val reciter = Reciters.require(id)
            val heard = SurahInVoice(1, reciter)
            repeat(200) {
                assertEquals(
                    reciter.riwaya,
                    ListeningShuffle.RECITER
                        .after(heard, random)
                        .reciter.riwaya,
                )
                assertEquals(
                    reciter.riwaya,
                    ListeningShuffle.ALL
                        .after(heard, random)
                        .reciter.riwaya,
                )
            }
        }
    }

    @Test
    fun everyVoiceCanBeShuffledAlsoTheOnlyOneOfItsRiwaya() {
        val random = Random(0)
        for (reciter in Reciters.all) {
            for (surah in reciter.surahs) {
                val heard = SurahInVoice(surah, reciter)
                for (shuffle in ListeningShuffle.entries - ListeningShuffle.OFF) {
                    val next = shuffle.after(heard, random)
                    assertTrue(next != heard && next.reciter.recites(next.surah), reciter.id)
                    assertEquals(reciter.riwaya, next.reciter.riwaya, reciter.id)
                }
            }
        }
    }

    @Test
    fun aVoiceWithSomeSurahsGoesOnToItsOwnAndIsDrawnForNoOther() {
        val partial = Reciters.require("saleh-talib")
        val after = { surah: Int -> ListeningShuffle.OFF.after(SurahInVoice(surah, partial)).surah }
        assertEquals(listOf(25, 34, 38), listOf(after(1), after(25), after(34)))
        // Its last surah ends the recitation, as «الناس» does for a whole one.
        assertTrue(listeningStep(AyahKey(86, 17), 1, false, false, after(86)).stop)
        val random = Random(0)
        repeat(500) {
            val surah = ListeningShuffle.SURAH.after(SurahInVoice(25, partial), random).surah
            assertTrue(surah != 25 && partial.recites(surah))
            // al-Baqarah is in few of the partial voices.
            assertTrue(
                ListeningShuffle.RECITER
                    .after(SurahInVoice(2, Reciters.all.first()), random)
                    .reciter
                    .recites(2),
            )
            val both = ListeningShuffle.ALL.after(SurahInVoice(25, partial), random)
            assertTrue(both.reciter.recites(both.surah))
        }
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
