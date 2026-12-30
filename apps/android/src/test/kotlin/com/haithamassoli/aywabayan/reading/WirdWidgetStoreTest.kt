package com.haithamassoli.aywabayan.reading

import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What the widget keeps between deliveries, and what it makes of the days of the version before. */
class WirdWidgetStoreTest {
    @Test
    fun theDaysOfTheVersionBeforeShowTheirOneWird() {
        // As 1.5.0 wrote them: a surah had no step, and «none» was a day with no wird.
        val old =
            """
            [{"day":20806,"state":"due","value":5,"target":15,"detail":"من ١٥ دقيقة","done":"أتممت وردك",
              "tap":"minutes","step":5,"tapped":0,"alone":true},
             {"day":20807,"state":"done","value":1,"target":1,"detail":"","done":"أتممت وردك",
              "tap":"surah","step":0,"tapped":0,"alone":true},
             {"day":20808,"state":"rest","value":0,"target":0,"detail":"يوم راحة","done":"",
              "tap":"minutes","step":5,"tapped":0,"alone":true}]
            """.trimIndent()

        val days = assertNotNull(wirdDaysOf(old, "وردي"))

        val row = days[0].rows.single()
        assertEquals("وردي", row.name)
        assertEquals(5 to 15, row.value to row.target)
        assertEquals("minutes" to 5, row.tap to row.step)
        // A tap on it opens «وردي»: there is no wird of that id to go on with.
        assertEquals("", row.id)
        assertEquals(1 to 1, days[1].done to days[1].asked)
        assertEquals("يوم راحة", days[2].note)
        assertEquals(emptyList(), days[2].rows)
    }

    @Test
    fun aDayComesBackAsItWasDelivered() {
        val rows = listOf(wird("khatma", value = 2, byHand = 1), wird("surah:18", "rest"))
        val day = WirdCardDay(20806, "due", 1, 3, 0.4, "أتممت وردك", "", rows)

        val back = assertNotNull(wirdDaysOf(json(listOf(day)), "وردي")).single()

        assertEquals(listOf(1, 3), listOf(back.done, back.asked))
        assertEquals(0.4, back.share)
        assertEquals(rows.map { it.id to it.state }, back.rows.map { it.id to it.state })
        assertEquals(rows.map { it.value to it.byHand }, back.rows.map { it.value to it.byHand })
        assertEquals(listOf(5, 5), back.rows.map { it.target })
    }

    @Test
    fun noWirdIsNotTheSameAsNothingDelivered() {
        assertEquals(emptyList(), wirdDaysOf("[]", "وردي"))
        assertNull(wirdDaysOf("{", "وردي"))
    }
}
