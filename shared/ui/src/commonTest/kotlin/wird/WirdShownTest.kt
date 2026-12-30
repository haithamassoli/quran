package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.hifz.HifzDayMode
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.after
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TODAY = 20_819
private const val MAGHRIB = 3

private val tafsir =
    WirdRecord().after(WirdCommand.Goal(WirdKind.TAFSIR, WirdUnit.MINUTES, List(7) { 10 }), TODAY)
private val khatma = tafsir.after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 20), TODAY), TODAY)

private fun hifz(
    done: Int = 0,
    total: Int = 3,
    paused: Boolean = false,
) = HifzToday(HifzDayMode.entries.first(), paused, done, total, minutes = 5, runs = emptyList())

/** «حفظي» has a record of its own, and the screen still shows one day of it and the wirds. */
internal class WirdShownTest {
    @Test
    fun whatIsLeftOfTodayCountsTheMemorizationWhileItAsksForSomething() {
        assertEquals(3, WirdShown(khatma, TODAY, hifz()).left)
        for (none in listOf(null, hifz(done = 3), hifz(total = 0), hifz(paused = true))) {
            assertEquals(2, WirdShown(khatma, TODAY, none).left)
        }
        assertEquals(0, WirdShown(khatma.after(WirdCommand.Pause(3), TODAY), TODAY, hifz()).left)
    }

    @Test
    fun theMemorizationIsAfterFajrAndKeepsItsStopOpen() {
        val read = khatma.after(WirdCommand.Add(TODAY, pages = 4), TODAY)
        assertTrue(WirdShown(read, TODAY, null).stops(emptyMap()).first().done)
        val fajr = WirdShown(read, TODAY, hifz()).stops(emptyMap()).first()
        assertFalse(fajr.done)
        assertTrue(fajr.hifz != null)
    }

    @Test
    fun aPrayerWithNothingOfTheDayIsNoStop() {
        assertEquals(listOf(MAGHRIB), WirdShown(tafsir, TODAY, hifz(total = 0)).stops(emptyMap()).map { it.prayer })
        assertEquals(listOf(0, MAGHRIB), WirdShown(tafsir, TODAY, hifz()).stops(emptyMap()).map { it.prayer })
    }
}
