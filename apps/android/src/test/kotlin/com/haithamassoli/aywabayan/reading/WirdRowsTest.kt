package com.haithamassoli.aywabayan.reading

import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which wirds a copy of «وردي» shows, and what their buttons do. */
class WirdRowsTest {
    private val khatma = wird("khatma", tap = "pages", step = 1)
    private val reading = wird("reading", tap = "pages", step = 1)
    private val kahf = wird("surah:18", "rest", tap = "", step = 0)
    private val today = day(10, khatma, reading, kahf)

    @Test
    fun aWirdKeptAloneShowsOnTheDaysItWaitsAndGivenUpItLeavesTheList() {
        assertEquals("surah:18", today.pinned("surah:18")?.id)
        assertNull(today.pinned("tafsir"))
        assertNull(today.pinned(null))
        // A wird that waits is not one of the day's.
        assertEquals(listOf("khatma", "reading"), today.asked().map { it.id })
    }

    @Test
    fun theChoicesAreTheWirdsStillHeldOfWhateverDay() {
        // A pause leaves out the surah of another day, which the day after it has again.
        val paused = day(10, khatma)
        val given = day(9, wird("tafsir"))
        val choices = listOf(given, paused, day(11, khatma, kahf)).choices(today = 10, pin = "surah:18")
        assertEquals(listOf("khatma", "surah:18"), choices.wirds.map { it.first })
        assertEquals("surah:18", choices.chosen)
        assertNull(listOf(today).choices(today = 10, pin = "tafsir").chosen)
    }

    @Test
    fun noButtonIsTakenForAnother() {
        // Android takes two pending intents for one unless this differs, and the khatma and the reading count alike.
        val presses =
            listOf(khatma, reading).flatMap { listOf(WirdPress(it.id, it.tap, 1), WirdPress(it.id, it.tap, -1)) } +
                WirdPress("surah:1", "surah.1", 1) + WirdPress("surah:11", "surah.11", 1)
        assertEquals(presses.size, presses.map { it.key }.toSet().size)
    }

    @Test
    fun aSurahIsTakenBackOnlyWhenItWasMarkedByHand() {
        val mulk = wird("surah:67", tap = "surah.67", step = 1)
        assertEquals(1, mulk.press()?.by)
        assertEquals(-1, mulk.copy(state = "done", byHand = 1).press()?.by)
        assertNull(mulk.copy(state = "done").press())
    }

    @Test
    fun theRowsStayWhereTheyAreForAMomentAfterAPress() {
        val order = HeldRows(10, listOf("khatma", "reading"), until = 100)
        val done = day(10, reading, khatma.copy(state = "done"), kahf)
        assertEquals(listOf("khatma", "reading", "surah:18"), done.held(order, now = 99).rows.map { it.id })
        assertEquals(done, done.held(order, now = 100))
        assertEquals(done.copy(day = 11), done.copy(day = 11).held(order, now = 99))
    }

    private fun day(
        day: Int,
        vararg rows: WirdCardRow,
    ) = WirdCardDay(day, "due", 0, rows.size, 0.0, "", "", rows.toList())
}

/** A wird as the shared code delivers it, of five of what [tap] counts. */
internal fun wird(
    id: String,
    state: String = "due",
    value: Int = 0,
    byHand: Int = 0,
    tap: String = "minutes",
    step: Int = 5,
) = WirdCardRow(id, id, state, value, 5, 0, 0, "", "", "", tap, step, 0, 0, byHand, 0, 0, 0, "")
