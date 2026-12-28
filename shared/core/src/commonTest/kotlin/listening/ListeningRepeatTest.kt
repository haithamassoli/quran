package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListeningRepeatTest {
    /** Every ayah heard from [start] on, until the repeat is complete or [limit] ayahs were. */
    private fun heard(
        repeat: ListeningRepeat,
        start: AyahKey = repeat.from,
        limit: Int = 100,
    ): List<String> {
        val keys = mutableListOf(start)
        var left: ListeningRepeat? = repeat
        while (keys.size < limit) {
            val step = left!!.after(keys.last())
            left = step.repeat ?: break
            keys += step.key
        }
        return keys.map { it.toString() }
    }

    @Test
    fun aPassageIsHeardAsOftenAsAskedAndTheRoundUnderWayCounts() {
        val passage = ListeningRepeat(RepeatScope.PASSAGE, AyahKey(18, 54), AyahKey(18, 55), 2)
        assertEquals(listOf("18:54", "18:55", "18:54", "18:55"), heard(passage))
        assertEquals(listOf("18:55", "18:54", "18:55"), heard(passage, AyahKey(18, 55)))
        assertEquals(7, heard(passage.copy(times = ListeningRepeat.ENDLESS), limit = 7).size)
    }

    @Test
    fun aPageRepeatsAcrossItsSurahs() {
        val page = ListeningRepeat(RepeatScope.PAGE, AyahKey(112, 1), AyahKey(114, 6), 2)
        val once = (1..4).map { "112:$it" } + (1..5).map { "113:$it" } + (1..6).map { "114:$it" }
        assertEquals(once + once, heard(page))
        assertEquals(1..5, page.within(113))
        assertNull(page.within(111))
    }

    @Test
    fun aSingleAyahGoesWithTheReaderAndAPassageDoesNot() {
        val ayah = ListeningRepeat(RepeatScope.AYAH, AyahKey(18, 54), AyahKey(18, 54), 3, round = 2)
        assertEquals(ayah.copy(from = AyahKey(18, 55), to = AyahKey(18, 55), round = 1), ayah.movedTo(AyahKey(18, 55)))
        assertNull(ayah.movedTo(AyahKey(19, 1)))
        val passage = ayah.copy(scope = RepeatScope.PASSAGE, to = AyahKey(18, 56))
        assertEquals(passage, passage.movedTo(AyahKey(18, 56)))
        assertNull(passage.movedTo(AyahKey(18, 57)))
    }
}
