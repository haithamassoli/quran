package com.haithamassoli.aywabayan.core.wird

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 2026-12-19, the first day of a week here. */
private const val SATURDAY = 20_806

private fun khatma(
    plan: WirdKhatmaPlan,
    first: Int = 1,
    last: Int = MUSHAF_PAGES,
) = WirdRecord().after(WirdCommand.Khatma(plan, SATURDAY, first, first, last), SATURDAY)

private fun WirdRecord.left(day: Int) = wirdOn(this, day, day).stands.first { it.kind == WirdKind.KHATMA }.left

/** Reads all that is asked from [SATURDAY] on, but on the days [missed], and tells the day the khatma was finished. */
private fun WirdRecord.finishedOn(missed: Set<Int> = emptySet()): Int {
    var record = this
    var day = SATURDAY
    while (record.khatma?.finished == null && day < SATURDAY + 700) {
        if (day !in missed) record = record.after(WirdCommand.Add(day, record.left(day)), day)
        day++
    }
    return day - 1
}

/** Plans of forty pages, a day to look at them on, and what was read on which day before. */
private fun lateCases() =
    listOf((0..6).toSet(), setOf(0, 2, 5)).flatMap { weekdays ->
        listOf(3, 7, 12).flatMap { length ->
            (SATURDAY..SATURDAY + length + 2).flatMap { today ->
                listOf(0 to 0, 0 to 1, 0 to 10, 0 to 15, 13 to 0, 4 to 6).map { (first, last) ->
                    val reads = listOf(SATURDAY to first, today to last).filter { it.second > 0 }
                    Triple(WirdKhatmaPlan(end = SATURDAY + length - 1, weekdays = weekdays), today, reads)
                }
            }
        }
    }

private fun WirdRecord.firstPortion(today: Int): Int? =
    (today..today + 60).firstNotNullOfOrNull { day ->
        wirdOn(this, day, today).stands.firstOrNull { it.kind == WirdKind.KHATMA && it.pending }?.target
    }

private fun WirdRecord.finishedFrom(today: Int): Int {
    var record = this
    var day = today
    while (record.khatma?.finished == null && day < today + 200) {
        record = record.after(WirdCommand.Add(day, record.left(day)), day)
        day++
    }
    return day - 1
}

class WirdAheadTest {
    @Test
    fun aJuzADayIsAKhatmaInThirtyDaysAndEachBeginsWhereItsJuzDoes() {
        val record = khatma(WirdKhatmaPlan(quarters = Quarters.IN_JUZ))
        val days = khatmaAhead(record, SATURDAY, 40)
        assertEquals(30, days.size)
        assertEquals(listOf(1, 22, 42, 62, 82), days.take(5).map { it.first })
        assertEquals(582 to 604, days.last().first to days.last().last)
        assertEquals(1 to 604, days.first().first to days.last().last)
        assertTrue(days.zipWithNext().all { (a, b) -> b.first == a.last + 1 })
        assertEquals(SATURDAY + 29, record.finishedOn())
        assertEquals(SATURDAY + 29, wirdOutlook(record, WirdCommand.Plan(WirdKhatmaPlan(quarters = 8)), SATURDAY)?.end)
    }

    @Test
    fun aDayMissedOfAnAmountMovesTheEndAndLeavesTheAmount() {
        val record = khatma(WirdKhatmaPlan(quarters = Quarters.IN_HIZB))
        assertEquals(record.left(SATURDAY), record.left(SATURDAY + 3))
        assertEquals(SATURDAY + 59, record.finishedOn())
        assertEquals(SATURDAY + 61, record.finishedOn(setOf(SATURDAY + 4, SATURDAY + 9)))
    }

    @Test
    fun aPageMoreIsMadeUpForByTheNextQuarter() {
        // The second quarter begins on page 5, the third on 7.
        val record = khatma(WirdKhatmaPlan(quarters = 1)).after(WirdCommand.Add(SATURDAY, 5), SATURDAY)
        assertEquals(1, record.left(SATURDAY + 1))
        // A part of the mushaf ends with itself, wherever its last quarter does.
        assertEquals(3, khatma(WirdKhatmaPlan(quarters = 8), 562, 564).left(SATURDAY))
    }

    @Test
    fun aLongReadingBringsTheEndOfAKhatmaInQuartersForward() {
        val juz = WirdKhatmaPlan(quarters = 8)
        val long = khatma(juz).after(WirdCommand.Add(SATURDAY, 81), SATURDAY)
        assertEquals(khatmaAhead(long, SATURDAY, 40).last().day, khatmaView(long, SATURDAY)?.expected)
        // The same on a day of rest.
        val rested = khatma(juz.copy(weekdays = (1..6).toSet())).after(WirdCommand.Add(SATURDAY, 61), SATURDAY)
        assertEquals(khatmaAhead(rested, SATURDAY, 40).last().day, khatmaView(rested, SATURDAY)?.expected)
    }

    @Test
    fun thePreviewIsWhatTheDaysThenAskFor() {
        val plans =
            listOf(WirdKhatmaPlan(rate = 7), WirdKhatmaPlan(end = SATURDAY + 40), WirdKhatmaPlan(quarters = 3))
        for (plan in plans.map { it.copy(weekdays = setOf(0, 2, 5)) }) {
            var record = khatma(plan)
            val days = khatmaAhead(record, SATURDAY, 4)
            assertEquals(listOf(1, 3, 6, 8), days.map { it.day - SATURDAY })
            for (ahead in days) {
                assertEquals(ahead.last - ahead.first + 1, record.left(ahead.day), "$plan")
                record = record.after(WirdCommand.Add(ahead.day, record.left(ahead.day)), ahead.day)
            }
        }
        val first = khatmaAhead(khatma(WirdKhatmaPlan(rate = 2)), SATURDAY, 1).single()
        assertEquals(listOf(1, 1, 2, 5), first.run { listOf(fromSurah, fromAyah, toSurah, toAyah) })
    }

    @Test
    fun aKhatmaIsLateOnlyOnceTheDaysLeftCannotTakeWhatWasMissed() {
        val end = SATURDAY + 29
        val record = khatma(WirdKhatmaPlan(end = end))
        assertNull(khatmaLate(record, SATURDAY + 10))
        val late = assertNotNull(khatmaLate(record, SATURDAY + 18))
        assertEquals(21 to end, late.rate to late.end)
        val raise = assertNotNull(late.raise)
        assertEquals(end to 51, raise.end to raise.rate)
        assertTrue(late.move.end > end && late.move.rate <= late.rate)
        for (way in listOf(late.move, raise)) {
            val after = record.after(way.command, SATURDAY + 18)
            assertNull(khatmaLate(after, SATURDAY + 18))
            assertEquals(way.rate, after.khatma?.rate)
        }
        // Too many pages a day are not offered.
        assertNull(assertNotNull(khatmaLate(record, SATURDAY + 25)).raise)
        // The day is over: it can only move.
        val over = assertNotNull(khatmaLate(record, end + 3))
        assertNull(over.raise)
        assertTrue(over.move.end > end + 3)
        assertNull(khatmaLate(khatma(WirdKhatmaPlan(rate = 1)), SATURDAY + 500))
        assertNull(khatmaLate(record.after(WirdCommand.Pause(9), SATURDAY + 18), SATURDAY + 18))
    }

    /** Ten pages a day, and twenty at most to catch up: what today read beyond that is off the days after it. */
    @Test
    fun aLongReadingBringsALateKhatmaBackByItself() {
        fun WirdRecord.reads(
            pages: Int,
            day: Int,
        ) = after(WirdCommand.Add(day, pages), day)

        val behind = khatma(WirdKhatmaPlan(end = SATURDAY + 9), last = 100).reads(56, SATURDAY)
        assertNotNull(khatmaLate(behind, SATURDAY + 8))
        assertNull(khatmaLate(behind.reads(35, SATURDAY + 8), SATURDAY + 8))
        // The same of what is read on a day of rest.
        val weekdays = WirdKhatmaPlan(end = SATURDAY + 19, weekdays = (0..4).toSet())
        val resting = khatma(weekdays, last = 150).reads(45, SATURDAY + 1)
        assertNotNull(khatmaLate(resting, SATURDAY + 14))
        assertNull(khatmaLate(resting.reads(10, SATURDAY + 14), SATURDAY + 14))
        // Three pages left on the last day, after twenty: with them it is read in time.
        val last = khatma(WirdKhatmaPlan(end = SATURDAY + 9), last = 100).reads(77, SATURDAY)
        assertEquals(23, assertNotNull(khatmaLate(last.reads(20, SATURDAY + 9), SATURDAY + 9)).raise?.rate)
    }

    /** Whatever was read and missed before: a way out says what the next day asks for, and ends when it says. */
    @Test
    fun aWayOutAsksForWhatItSaysAndEndsOnItsDay() {
        var ways = 0
        for ((plan, today, reads) in lateCases()) {
            var record = khatma(plan, last = 40)
            for ((day, pages) in reads) record = record.after(WirdCommand.Add(day, pages), day)
            val late = khatmaLate(record, today) ?: continue
            for (way in listOfNotNull(late.raise, late.move)) {
                val after = record.after(way.command, today)
                val name = "$plan, read $reads until $today: $way"
                assertNull(khatmaLate(after, today), name)
                assertEquals(way.rate, after.firstPortion(today), name)
                // The settings name the amount of the plan.
                assertEquals(way.rate, after.khatma?.rate, name)
                assertTrue(after.finishedFrom(today) <= way.end, name)
                ways++
            }
        }
        assertTrue(ways > 50)
    }

    @Test
    fun aPageReadAheadLeavesTheQuartersWhereTheyAre() {
        // The quarters begin on pages 1, 5, 7 and 9: page 8 is read, and the four of the first are still to come.
        val record = khatma(WirdKhatmaPlan(quarters = 1)).after(WirdCommand.Read(SATURDAY, 60, 0, listOf(8)), SATURDAY)
        assertEquals(4, wirdOn(record, SATURDAY, SATURDAY).stands.first().target)
        val days = khatmaAhead(record, SATURDAY + 1, 4).map { it.first to it.last }
        assertEquals(listOf(1 to 4, 5 to 6, 7 to 7, 9 to 10), days)
        // A day that goes on past it does not count it.
        val ten = record.after(WirdCommand.Plan(WirdKhatmaPlan(rate = 10)), SATURDAY + 1)
        val past = khatmaAhead(ten, SATURDAY + 1, 2).map { Triple(it.first, it.last, it.pages) }
        assertEquals(listOf(Triple(1, 11, 10), Triple(12, 21, 10)), past)
        val juz =
            khatma(
                WirdKhatmaPlan(quarters = 1),
                last = 21,
            ).after(WirdCommand.Read(SATURDAY, 60, 0, listOf(8)), SATURDAY)
        assertEquals(khatmaAhead(juz, SATURDAY, 40).last().day, khatmaView(juz, SATURDAY)?.expected)
        // Read again the day after, it is no page of that day.
        val again =
            listOf(listOf(1, 2), listOf(8)).fold(record) { read, pages ->
                read.after(WirdCommand.Read(SATURDAY + 1, 60, 0, pages), SATURDAY + 1)
            }
        assertEquals(2, again.left(SATURDAY + 1))
        // Set to page 3 after that, the day has the rest of its quarter: page 8 was of the day before.
        val at =
            record
                .after(WirdCommand.Read(SATURDAY + 1, 60, 0, listOf(1)), SATURDAY + 1)
                .after(WirdCommand.Plan(WirdKhatmaPlan(quarters = 1), at = 3), SATURDAY + 1)
        assertEquals(2, at.left(SATURDAY + 1))
        // In order, the end of the day does not move along with the reader.
        val begun =
            khatma(
                WirdKhatmaPlan(quarters = 1),
            ).after(WirdCommand.Read(SATURDAY, 90, 0, listOf(1, 2)), SATURDAY)
        assertEquals(2, begun.left(SATURDAY))
        assertEquals(5, khatmaAhead(begun, SATURDAY + 1, 2).last().first)
    }

    @Test
    fun theDayItEndsWaitsForAPause() {
        val record = khatma(WirdKhatmaPlan(quarters = 1), last = 21)
        assertEquals(SATURDAY + 7, khatmaView(record, SATURDAY)?.expected)
        assertEquals(SATURDAY + 14, khatmaView(record.after(WirdCommand.Pause(7), SATURDAY), SATURDAY)?.expected)
        val stopped = record.after(WirdCommand.Pause(), SATURDAY)
        assertNull(khatmaView(stopped, SATURDAY)?.expected)
        assertNull(wirdOutlook(stopped, WirdCommand.Plan(WirdKhatmaPlan(quarters = 1)), SATURDAY)?.end)
        // Read during the pause, its pages are off the days after it.
        val read = record.after(WirdCommand.Pause(7), SATURDAY).after(WirdCommand.Add(SATURDAY, 4), SATURDAY)
        assertEquals(khatmaAhead(read, SATURDAY, 40).last().day, khatmaView(read, SATURDAY)?.expected)
        val pages = khatma(WirdKhatmaPlan(rate = 3), last = 21).after(WirdCommand.Pause(7), SATURDAY)
        assertEquals(SATURDAY + 13, khatmaView(pages, SATURDAY)?.expected)
    }

    @Test
    fun aNewDayToFinishByTellsWhatTheDaysAfterAPortionReadAskFor() {
        val record = khatma(WirdKhatmaPlan(rate = 5), last = 21).after(WirdCommand.Add(SATURDAY, 17), SATURDAY)
        val plan = WirdCommand.Plan(WirdKhatmaPlan(end = SATURDAY + 2))
        val outlook = assertNotNull(wirdOutlook(record, plan, SATURDAY))
        assertEquals(listOf(SATURDAY + 1, SATURDAY + 2, 2), listOf(outlook.from, outlook.end, outlook.target))
        assertEquals(2, record.after(plan, SATURDAY).khatma?.rate)
    }

    @Test
    fun aHizbADayIsNotTheReadyWirdOfTenPages() {
        val record = khatma(WirdKhatmaPlan(quarters = Quarters.IN_HIZB)).after(WirdCommand.Add(SATURDAY, 10), SATURDAY)
        assertTrue(record.offers(SATURDAY + 1).none { it.template == WirdTemplate.PRAYERS && it.set })
    }

    @Test
    fun aRecordWithQuartersIsReadBackAndAnImpossibleOneIsMadePossible() {
        val record = khatma(WirdKhatmaPlan(quarters = 2))
        assertEquals(record, decodeWird(encodeWird(record)))
        val broken = encodeWird(record).replace("\"quarters\":2", "\"quarters\":-4")
        assertEquals(1, decodeWird(broken)?.khatma?.quarters)
    }
}
