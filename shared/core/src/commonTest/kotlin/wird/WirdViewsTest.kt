package com.haithamassoli.aywabayan.core.wird

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 2026-12-19, the first day of a week here. */
private const val SATURDAY = 20_806
private const val WEDNESDAY = SATURDAY + 4
private const val FRIDAY = SATURDAY + 6
private const val KAHF = 18
private const val MULK = 67
private val EveryDay = (0..6).toSet()

/** What the page is for: a khatma, minutes of tafsir, a surah every night and one on Fridays. */
private val several =
    WirdRecord()
        .after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 20), SATURDAY), SATURDAY)
        .after(WirdCommand.Goal(WirdKind.TAFSIR, WirdUnit.MINUTES, List(7) { 10 }), SATURDAY)
        .after(WirdCommand.Surah(MULK, EveryDay), SATURDAY)
        .after(WirdCommand.Surah(KAHF, setOf(5)), SATURDAY)

private fun WirdRecord.hand(
    day: Int,
    pages: Int = 0,
    tafsir: Int = 0,
    vararg surahs: Int,
) = after(WirdCommand.Add(day, pages, tafsir = tafsir, surahs = surahs.toList()), day)

/** The agenda, the board and the prayers of several wirds at once. */
class WirdViewsTest {
    @Test
    fun aDayListsWhatItAsksForAndNamesWhatWaits() {
        val agenda = wirdAgenda(several, WEDNESDAY, WEDNESDAY)
        assertEquals(listOf(null, null, MULK), agenda.items.map { it.stand.surah })
        assertEquals(1 to 20, agenda.items.first().run { first to last })
        assertEquals(listOf(WirdLater(WirdKind.SURAH, FRIDAY, listOf(5), KAHF)), agenda.later)
        // On its day it is one of the others, and waits for nothing.
        val friday = wirdAgenda(several, FRIDAY, FRIDAY)
        assertEquals(listOf(KAHF, MULK), friday.items.mapNotNull { it.stand.surah })
        assertTrue(friday.later.isEmpty())
    }

    @Test
    fun whatIsDoneGoesUnderWhatIsLeftAndTheKhatmaSaysWhereItGoesOn() {
        val read = several.hand(WEDNESDAY, pages = 8, tafsir = 10)
        val agenda = wirdAgenda(read, WEDNESDAY, WEDNESDAY)
        assertEquals(listOf(WirdKind.KHATMA, WirdKind.SURAH, WirdKind.TAFSIR), agenda.items.map { it.stand.kind })
        assertEquals(9 to 20, agenda.items.first().run { first to last })
        assertEquals(1 to 3, agenda.whole.run { done to asked })
        // The khatma done, the ring in the reader goes on to the next one instead of staying full.
        val khatma = read.hand(WEDNESDAY, pages = 12)
        assertEquals(MULK, wirdOn(khatma, WEDNESDAY, WEDNESDAY).main?.surah)
        val done = wirdAgenda(khatma, WEDNESDAY, WEDNESDAY).items.first { it.stand.kind == WirdKind.KHATMA }
        assertEquals(1 to 20, done.run { first to last })
    }

    @Test
    fun aDayToComeTellsThePagesTheDaysBeforeItLeave() {
        val friday = wirdAgenda(several.hand(WEDNESDAY, pages = 8), FRIDAY, WEDNESDAY).items.first()
        assertEquals(listOf(20, 41, 60), listOf(friday.stand.target, friday.first, friday.last))
        // An earlier day only knows how many pages were read.
        val past = wirdAgenda(several.hand(SATURDAY, pages = 8), SATURDAY, WEDNESDAY).items.first()
        assertNull(past.first)
    }

    @Test
    fun aKhatmaStillToBeginWaitsForItsDay() {
        val later = WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 20), FRIDAY + 7), WEDNESDAY)
        assertEquals(FRIDAY + 7, wirdAgenda(later, WEDNESDAY, WEDNESDAY).later.single().day)
        // Given up, a surah waits for no day.
        val without = several.after(WirdCommand.Surah(KAHF, emptySet()), WEDNESDAY)
        assertTrue(wirdAgenda(without, WEDNESDAY, WEDNESDAY).later.isEmpty())
    }

    @Test
    fun aWeekHasALineForEachWirdAndADayIsDoneWithAllOfThem() {
        val sunday = SATURDAY + 1
        val read = several.hand(sunday, 20, 10, MULK).hand(sunday + 1, 20, 10)
        val board = wirdBoard(read, WirdSpan.WEEK, 0, WEDNESDAY)
        assertEquals(listOf(null, null, KAHF, MULK), board.lines.map { it.surah })
        val states = board.days.map { it.whole.state }
        assertEquals(listOf(WirdState.DONE, WirdState.PART, WirdState.MISSED), states.subList(1, 4))
        assertEquals(WirdState.DUE, states[4])
        // The day they began and today are not held against the reader.
        assertEquals(1 to 3, board.run { done to asked })
        assertEquals(40, board.read)
        val kahf =
            board.lines
                .first { it.surah == KAHF }
                .cells
                .map { it.state }
        assertEquals(List(6) { WirdState.REST } + WirdState.DUE, kahf)
    }

    @Test
    fun aYearCountsTheDaysOfItsMonths() {
        val sunday = SATURDAY + 1
        val board = wirdBoard(several.hand(sunday, 20, 10, MULK), WirdSpan.YEAR, 0, WEDNESDAY)
        assertEquals(12, board.days.size)
        assertEquals(WirdWhole(WirdState.PART, 1, 3, 1 / 3.0), board.days.last().whole)
        assertEquals(
            WirdState.NONE,
            board.days
                .first()
                .whole.state,
        )
    }

    @Test
    fun aWirdBegunOnADayTakesNothingFromWhatWasDoneOnIt() {
        val every = { minutes: Int -> List(DAYS_IN_WEEK) { minutes } }
        val sunday = SATURDAY + 1
        val record =
            WirdRecord()
                .after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, every(10)), SATURDAY)
                .after(WirdCommand.Goal(WirdKind.TAFSIR, WirdUnit.MINUTES, every(10)), sunday)
                .after(WirdCommand.Read(sunday, seconds = 600), sunday)
        val week = wirdBoard(record, WirdSpan.WEEK, 0, sunday + 1)
        assertEquals(1 to 1, week.done to week.asked)
        val month = wirdBoard(record, WirdSpan.YEAR, 0, sunday + 1).days.last()
        assertEquals(WirdWhole(WirdState.DONE, 1, 1, 1.0), month.whole)
    }

    // The widget can begin a day before the app does, and with a press that was taken back at once.
    @Test
    fun aTapTakenBackBeginsTheDayAnew() {
        val yesterday = several.after(WirdCommand.Read(WEDNESDAY, pages = listOf(1)), WEDNESDAY)
        val taps = WirdCommand.Widget(WEDNESDAY + 1, WirdTaps(pages = 1, pagesBack = 1))
        val today = yesterday.after(taps, WEDNESDAY + 1)
        val again = today.after(WirdCommand.Read(WEDNESDAY + 1, pages = listOf(1)), WEDNESDAY + 1)
        assertEquals(1, again.readOn(WEDNESDAY + 1).pages)
    }

    // The phone went back over midnight: the record is on Thursday, and the widget counts for Wednesday again.
    @Test
    fun whatTheWidgetCountsAfterAFlightWestIsTakenInOnce() {
        val thursday = several.after(WirdCommand.Read(WEDNESDAY + 1, seconds = 60), WEDNESDAY + 1)
        val taps = WirdCommand.Widget(WEDNESDAY, WirdTaps(pages = 2))
        val once = thursday.after(taps, WEDNESDAY)
        assertEquals(2, once.readOn(WEDNESDAY + 1).handPages)
        assertEquals(once, once.after(taps, WEDNESDAY))
        assertEquals(once, once.after(taps, WEDNESDAY + 1))
        // The next day is counted from its own first press.
        val next = once.after(WirdCommand.Widget(WEDNESDAY + 1, WirdTaps(pages = 1)), WEDNESDAY + 1)
        assertEquals(3, next.readOn(WEDNESDAY + 1).handPages)
    }

    @Test
    fun aBackupKeepsWhatTheDeviceKnewOfItsWidget() {
        val backup = several.hand(WEDNESDAY, pages = 1)
        val yesterday = WirdCommand.Widget(WEDNESDAY - 1, WirdTaps(pages = 3))
        val today = WirdCommand.Widget(WEDNESDAY, WirdTaps(pages = 2))
        val device = several.after(yesterday, WEDNESDAY - 1).after(today, WEDNESDAY)
        val restored = backup.knowingTapsOf(device)
        // The widget says its totals again, and they add nothing to what the backup says was read.
        val told = restored.after(yesterday, WEDNESDAY).after(today, WEDNESDAY)
        assertEquals(restored, told)
        assertEquals(1, told.days.sumOf { it.handPages })
        // Another phone is a day ahead: what its widget counted there begins no day in a record of this one.
        val ahead = WirdCommand.Widget(WEDNESDAY + 1, WirdTaps(pages = 1))
        val imported = several.after(ahead, WEDNESDAY + 1).knowingTapsOf(several)
        assertEquals(several, several.knowingTapsOf(imported))
    }

    @Test
    fun aKhatmaAsksForNothingAfterTheDayItEndsOn() {
        val khatma = WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 302), WEDNESDAY), WEDNESDAY)
        val agendas = wirdAgendas(khatma, WEDNESDAY..WEDNESDAY + 3, WEDNESDAY, planned = true)
        assertEquals(listOf(1 to 302, 303 to 604), agendas.take(2).map { it.items.single().run { first to last } })
        assertTrue(agendas.drop(2).all { it.items.isEmpty() && it.later.isEmpty() })
    }

    @Test
    fun aSurahReadInPartTodayIsWholeTomorrow() {
        val mulk = WirdRecord().after(WirdCommand.Surah(MULK, EveryDay), WEDNESDAY)
        val read = mulk.after(WirdCommand.Read(WEDNESDAY, pages = listOf(562)), WEDNESDAY)
        assertEquals(563, wirdAgenda(read, WEDNESDAY, WEDNESDAY).items.single().first)
        assertEquals(562, wirdAgenda(read, WEDNESDAY + 1, WEDNESDAY).items.single().first)
    }

    // The app plans on: tomorrow after today's portion. A widget that comes to tomorrow alone knows what was read.
    @Test
    fun aDayToComeGoesOnFromWhatWasReadUnlessThePlanIsKept() {
        val khatma = WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 20), from = WEDNESDAY), WEDNESDAY)

        fun tomorrow(planned: Boolean) =
            wirdAgendas(khatma, WEDNESDAY..WEDNESDAY + 1, WEDNESDAY, planned).last().items.single()
        assertEquals(21 to 40, tomorrow(planned = true).run { first to last })
        assertEquals(1 to 20, tomorrow(planned = false).run { first to last })
    }

    @Test
    fun anyReadingFillsADayOfAnOpenWirdAlone() {
        val tuesday = WEDNESDAY - 1
        val open = WirdCommand.Goal(WirdKind.READING, WirdUnit.OPEN, List(DAYS_IN_WEEK) { 0 })
        val read = WirdRecord().after(open, tuesday).after(WirdCommand.Read(tuesday, seconds = 60), tuesday)
        assertEquals(WirdWhole(WirdState.OPEN, share = 1.0), wirdAgenda(read, tuesday, WEDNESDAY).whole)
        assertEquals(WirdWhole(WirdState.OPEN), wirdAgenda(read, WEDNESDAY, WEDNESDAY).whole)
    }

    @Test
    fun thePrayersShareOutTheSamePortion() {
        val stops = wirdPrayers(several.hand(WEDNESDAY, pages = 5), WEDNESDAY)
        val khatma = stops.map { stop -> stop.parts.first { it.kind == WirdKind.KHATMA } }
        assertEquals(listOf(1 to 4, 5 to 8, 9 to 12, 13 to 16, 17 to 20), khatma.map { it.first to it.last })
        assertEquals(listOf(true, false, false, false, false), khatma.map { it.done })
        assertEquals(
            MULK,
            stops
                .last()
                .parts
                .last()
                .surah,
        )
        assertEquals(
            0,
            wirdPrayers(several, WEDNESDAY, mapOf(MULK to 0)).indexOfFirst { stop ->
                stop.parts.any {
                    it.surah ==
                        MULK
                }
            },
        )
        // Fewer pages than prayers are read at once, and none is lost or read twice.
        val seven = WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 7), SATURDAY), SATURDAY)
        assertEquals(7, wirdPrayers(seven, SATURDAY).sumOf { stop -> stop.parts.sumOf { it.amount } })
        val three = WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 3), SATURDAY), SATURDAY)
        assertEquals(listOf(1, 0, 0, 0, 0), wirdPrayers(three, SATURDAY).map { it.parts.size })
    }

    @Test
    fun whatTheWidgetTookBackIsTakenInOnceAndLeavesWhatTheAppCounted() {
        val read = several.after(WirdCommand.Read(WEDNESDAY, seconds = 60, pages = listOf(1)), WEDNESDAY)

        fun WirdRecord.taps(taps: WirdTaps) = after(WirdCommand.Widget(WEDNESDAY, taps), WEDNESDAY)
        val added = read.taps(WirdTaps(pages = 2, surahs = mapOf(MULK to 1)))
        assertEquals(3, added.days.last().khatma)
        assertTrue(MULK in added.days.last().handSurahs)
        val back = WirdTaps(pages = 2, pagesBack = 2, surahs = mapOf(MULK to 2))
        val undone = added.taps(back).taps(back)
        assertEquals(1, undone.days.last().khatma)
        assertTrue(
            undone.days
                .last()
                .handSurahs
                .isEmpty(),
        )
        // Pressed and taken back before the app looked: nothing of it, then or later.
        assertEquals(
            1,
            read
                .taps(back)
                .taps(back)
                .days
                .last()
                .allPages,
        )
        // Marked in the app since: what the widget last said is known already and does not come again.
        val marked = undone.hand(WEDNESDAY, 0, 0, MULK).taps(back)
        assertTrue(MULK in marked.days.last().handSurahs)
        assertEquals(undone, decodeWird(encodeWird(undone)))
    }
}
