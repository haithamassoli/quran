package com.haithamassoli.aywabayan.core.wird

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 2026-12-19, the first day of a week here. */
private const val SATURDAY = 20_806
private const val SUNDAY = SATURDAY + 1

private val EveryDay = List(7) { 15 }

private fun reading(
    amounts: List<Int> = EveryDay,
    unit: WirdUnit = WirdUnit.MINUTES,
    from: Int = SATURDAY,
) = WirdRecord().after(WirdCommand.Goal(WirdKind.READING, unit, amounts), from)

private fun khatma(
    plan: WirdKhatmaPlan = WirdKhatmaPlan(rate = 20),
    from: Int = SATURDAY,
    today: Int = from,
    at: Int = 1,
) = WirdRecord().after(WirdCommand.Khatma(plan, from, at), today)

private fun WirdRecord.minutes(
    day: Int,
    minutes: Int,
) = after(WirdCommand.Read(day, minutes * 60), day)

private fun WirdRecord.pages(
    day: Int,
    pages: IntRange,
) = after(WirdCommand.Read(day, pages.count() * 60, pages = pages.toList()), day)

private fun WirdRecord.add(
    day: Int,
    pages: Int = 0,
    minutes: Int = 0,
) = after(WirdCommand.Add(day, pages, minutes), day)

private fun WirdRecord.stand(
    kind: WirdKind,
    day: Int,
    today: Int = day,
) = assertNotNull(wirdOn(this, day, today).stands.find { it.kind == kind })

private fun WirdRecord.week(
    kind: WirdKind,
    today: Int,
    ago: Int = 0,
) = wirdProgress(this, kind, WirdSpan.WEEK, ago, today)

class WirdTest {
    @Test
    fun eachDayOfTheWeekHasItsOwnAmountAndZeroIsRest() {
        // Sunday first: a quarter of an hour on weekdays, an hour on Friday, nothing on Saturday.
        val record = reading(listOf(15, 15, 15, 15, 15, 60, 0)).minutes(SUNDAY, 10)
        assertEquals(WirdState.REST, record.stand(WirdKind.READING, SATURDAY).state)
        assertEquals(60, record.stand(WirdKind.READING, SATURDAY + 6).target)
        assertEquals(5, record.stand(WirdKind.READING, SUNDAY).left)
        assertEquals(WirdState.DUE, record.stand(WirdKind.READING, SUNDAY).state)
        assertEquals(WirdState.PART, record.stand(WirdKind.READING, SUNDAY, SUNDAY + 1).state)
    }

    @Test
    fun aGoalChangedTodayLeavesTheDaysBeforeAsTheyWere() {
        val record =
            reading()
                .minutes(SATURDAY, 15)
                .minutes(SUNDAY, 20)
                .after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, List(7) { 45 }), SUNDAY)
                .after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, List(7) { 30 }), SUNDAY)
        assertEquals(2, record.reading.size)
        assertEquals(WirdState.DONE, record.stand(WirdKind.READING, SATURDAY, SUNDAY).state)
        assertEquals(10, record.stand(WirdKind.READING, SUNDAY).left)
    }

    @Test
    fun commitmentLeavesOutTodayRestPausesAndTheDayItBegan() {
        // Begun on Saturday with nothing read, done on Sunday, missed on Monday, paused on Tuesday, part on Wednesday.
        val record =
            reading()
                .minutes(SUNDAY, 16)
                .after(WirdCommand.Pause(1), SUNDAY + 2)
                .minutes(SUNDAY + 3, 10)
                .minutes(SUNDAY + 4, 1)
        val week = record.week(WirdKind.READING, SUNDAY + 4)
        assertEquals(listOf(1, 3), listOf(week.done, week.asked))
        assertEquals(56, week.share)
        assertEquals(27, week.total)
        assertNull(week.commitment)
        assertNull(week.before)
        assertEquals(WirdState.PAUSED, week.bars[3].state)
        assertEquals(WirdState.DUE, week.bars.last().state)
    }

    @Test
    fun aDayDoneBeforeAPauseStaysDone() {
        val record = reading().minutes(SUNDAY, 15).after(WirdCommand.Pause(3), SUNDAY)
        assertEquals(WirdState.DONE, record.stand(WirdKind.READING, SUNDAY).state)
        assertEquals(WirdState.PAUSED, record.stand(WirdKind.READING, SUNDAY + 2).state)
        assertEquals(WirdState.DUE, record.stand(WirdKind.READING, SUNDAY + 3, SUNDAY + 3).state)
        assertTrue(record.after(WirdCommand.Resume, SUNDAY).pauses.isEmpty())
    }

    @Test
    fun aPageCountsOnceADayAndOnceInTheKhatma() {
        val record = khatma().pages(SATURDAY, 1..3).pages(SATURDAY, 3..4).pages(SUNDAY, 4..5)
        assertEquals(listOf(4, 2), record.days.map { it.pages })
        assertEquals(listOf(4, 1), record.days.map { it.khatma })
        assertEquals(6, record.khatma?.next)
    }

    @Test
    fun aSurahReadFarAheadIsNotThePortionOfTheKhatma() {
        val record = khatma(at = 100).pages(SATURDAY, 293..304)
        assertEquals(12, record.days.single().pages)
        assertEquals(0, record.stand(WirdKind.KHATMA, SATURDAY).value)
        assertEquals(100, record.khatma?.next)
        // Reached the same day, it is.
        assertEquals(
            305,
            khatma(at = 280)
                .pages(SATURDAY, 302..304)
                .pages(SATURDAY, 280..301)
                .khatma
                ?.next,
        )
    }

    @Test
    fun aKhatmaSetBackCountsThePagesReadAgain() {
        val record = khatma().pages(SATURDAY, 1..10).after(WirdCommand.Plan(WirdKhatmaPlan(), at = 5), SATURDAY)
        assertEquals(6, record.pages(SATURDAY, 5..5).khatma?.next)
        val again = record.pages(SATURDAY, 5..10)
        // Once for the day, and once for the khatma.
        assertEquals(listOf(10, 10), again.days.single().run { listOf(pages, khatma) })
    }

    @Test
    fun aPageTurnedTooSoonDoesNotStopTheKhatma() {
        val once = khatma().pages(SATURDAY, 1..9).pages(SATURDAY, 11..11)
        assertEquals(10, once.khatma?.next)
        assertEquals(13, once.pages(SATURDAY, 12..12).khatma?.next)
        // Pages left out on purpose stay to be read, and the khatma goes on after them.
        val jumped = khatma().pages(SATURDAY, 1..9).pages(SATURDAY, 20..60)
        assertEquals(10, jumped.khatma?.next)
        assertEquals(50, jumped.khatma?.read?.size)
        // The last page alone, which many read by itself, does not finish it.
        assertNull(khatma(at = 603).pages(SATURDAY, 604..604).khatma?.finished)
    }

    @Test
    fun missedDaysAreSpreadOverTheDaysLeftButNeverToMoreThanTwiceThePlan() {
        val plan = WirdKhatmaPlan(end = SATURDAY + 29)
        val record = khatma(plan)
        assertEquals(21, record.stand(WirdKind.KHATMA, SATURDAY).target)
        assertEquals(25, record.stand(WirdKind.KHATMA, SATURDAY + 5, SATURDAY + 5).target)
        assertEquals(42, record.stand(WirdKind.KHATMA, SATURDAY + 29, SATURDAY + 29).target)
        // Past its day it goes on as planned.
        assertEquals(21, record.stand(WirdKind.KHATMA, SATURDAY + 40, SATURDAY + 40).target)
    }

    @Test
    fun theKhatmaPortionDoesNotChangeWhileItIsRead() {
        val record = khatma(WirdKhatmaPlan(end = SATURDAY + 29))
        val target = record.stand(WirdKind.KHATMA, SUNDAY).target
        val after = record.pages(SUNDAY, 1..10)
        assertEquals(target, after.stand(WirdKind.KHATMA, SUNDAY).target)
        assertEquals(target, after.pages(SUNDAY + 1, 11..40).stand(WirdKind.KHATMA, SUNDAY, SUNDAY + 1).target)
    }

    @Test
    fun aKhatmaToComeTakesNoPagesBeforeItStarts() {
        val record = khatma(from = SATURDAY + 10, today = SATURDAY).pages(SATURDAY, 1..5)
        assertTrue(wirdOn(record, SATURDAY, SATURDAY).stands.isEmpty())
        assertEquals(1, record.khatma?.next)
        assertEquals(20, record.stand(WirdKind.KHATMA, SATURDAY + 10, SATURDAY).target)
    }

    @Test
    fun aKhatmaToComeCanBeginSooner() {
        val record = khatma(WirdKhatmaPlan(end = SATURDAY + 40), from = SATURDAY + 10, today = SATURDAY)
        val plan = WirdKhatmaPlan(end = SATURDAY + 29)
        val sooner = record.after(WirdCommand.Plan(plan, from = SATURDAY), SATURDAY)
        assertEquals(listOf(SATURDAY, 21), sooner.khatma?.run { listOf(from, rate) })
        assertEquals(21, sooner.stand(WirdKind.KHATMA, SATURDAY).target)
        // And later: the days until then ask for nothing.
        val later = record.after(WirdCommand.Plan(plan, from = SATURDAY + 20), SATURDAY)
        assertTrue((SATURDAY..SATURDAY + 19).all { wirdOn(later, it, SATURDAY).stands.isEmpty() })
        assertEquals(SATURDAY + 20, later.khatma?.from)
        // One that has begun keeps the day it did.
        assertEquals(SATURDAY, sooner.after(WirdCommand.Plan(plan, from = SUNDAY), SUNDAY).khatma?.from)
    }

    @Test
    fun aKhatmaAfterOneGivenUpTheSameDayTakesNoneOfItsPages() {
        val record = khatma().pages(SATURDAY, 1..5).after(WirdCommand.End(WirdKind.KHATMA), SATURDAY)
        val again = record.after(WirdCommand.Khatma(WirdKhatmaPlan(), SATURDAY), SATURDAY)
        assertEquals(SUNDAY, again.khatma?.from)
        assertEquals(
            setOf(1),
            again
                .pages(SATURDAY, 6..6)
                .pages(SUNDAY, 1..1)
                .khatma
                ?.read,
        )
    }

    @Test
    fun finishingAKhatmaKeepsItAndTheNextOneStartsClean() {
        val record = khatma(at = 590).pages(SATURDAY, 590..604)
        assertEquals(SATURDAY, record.khatma?.finished)
        assertEquals(WirdState.DONE, record.stand(WirdKind.KHATMA, SATURDAY).state)
        assertTrue(wirdOn(record, SUNDAY, SUNDAY).stands.isEmpty())
        val ended = record.after(WirdCommand.End(WirdKind.KHATMA), SATURDAY)
        assertEquals(WirdState.DONE, ended.stand(WirdKind.KHATMA, SATURDAY).state)
        // The last pages of it, added to the day before, do not finish it then.
        val added = khatma(at = 590).pages(SUNDAY, 590..600).add(SATURDAY, pages = 4)
        assertEquals(SUNDAY, added.khatma?.finished)
        val again = record.after(WirdCommand.Khatma(WirdKhatmaPlan(), SUNDAY + 3), SUNDAY + 3)
        assertEquals(1, again.khatmas.size)
        assertEquals(0, again.khatma?.read?.size)
        assertEquals(WirdState.DONE, again.stand(WirdKind.KHATMA, SATURDAY, SUNDAY + 3).state)
        // The days between the two asked for nothing.
        assertEquals(1, again.week(WirdKind.KHATMA, SUNDAY + 4).asked)
    }

    @Test
    fun undoingPagesAddedByHandKeepsThoseReadInTheAppSince() {
        val record = khatma().add(SATURDAY, pages = 5).pages(SATURDAY, 4..6)
        assertEquals(6, record.days.single().allPages)
        assertEquals(6, record.stand(WirdKind.KHATMA, SATURDAY).value)
        val undone = record.add(SATURDAY, pages = -5)
        assertEquals(setOf(4, 5, 6), undone.khatma?.read)
        assertEquals(3, undone.days.single().allPages)
        // More minutes on the same page bring nothing back.
        assertEquals(undone.khatma, undone.minutes(SATURDAY, 1).khatma)
        // Pages read far ahead, then passed by hand, stay read too.
        val ahead = khatma().pages(SATURDAY, 30..31).add(SATURDAY, pages = 40).add(SATURDAY, pages = -40)
        assertEquals(setOf(30, 31), ahead.khatma?.read)
    }

    @Test
    fun completingFromThePaperMushafAddsWhatIsLeftOnceAndCanBeUndone() {
        val record =
            khatma(
                WirdKhatmaPlan(rate = 4),
            ).after(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, EveryDay), SATURDAY)
        val more = assertNotNull(record.toComplete(SATURDAY))
        // Four pages at two minutes each are eight of the fifteen minutes.
        assertEquals(WirdCommand.Add(SATURDAY, pages = 4, minutes = 7), more)
        val done = record.after(more, SUNDAY)
        assertTrue(wirdOn(done, SATURDAY, SATURDAY).done)
        assertNull(done.toComplete(SATURDAY))
        val undone = done.after(more.undone(), SUNDAY)
        assertEquals(0, undone.khatma?.read?.size)
        assertEquals(0, undone.days.single().readSeconds)
    }

    @Test
    fun pagesByHandOfAnEarlierDayCanStillBeUndone() {
        val more = WirdCommand.Add(SATURDAY, pages = 4)
        val record = khatma().after(more, SATURDAY).pages(SUNDAY, 4..6)
        val undone = record.after(more.undone(), SUNDAY)
        // Page 4 was read in the app since.
        assertEquals(setOf(4, 5, 6), undone.khatma?.read)
        assertEquals(0, undone.days.first().handPages)
        assertEquals(
            setOf(4, 5, 6, 7),
            record
                .pages(SUNDAY + 1, 7..7)
                .after(more.undone(), SUNDAY + 1)
                .khatma
                ?.read,
        )
    }

    @Test
    fun aChangeOfUnitLeavesNoLineOfTheOtherOverTheBars() {
        val record =
            reading().minutes(SATURDAY, 15).after(
                WirdCommand.Goal(WirdKind.READING, WirdUnit.PAGES, List(7) { 5 }),
                SUNDAY,
            )
        assertEquals(
            listOf(0, 5),
            record
                .week(WirdKind.READING, SUNDAY)
                .bars
                .take(2)
                .map { it.target },
        )
    }

    @Test
    fun whatTheWidgetCountedIsAddedOnceEvenAfterMidnight() {
        val taps = WirdCommand.Widget(SATURDAY, WirdTaps(pages = 2))
        val record = khatma().pages(SUNDAY, 1..1).after(taps, SUNDAY).after(taps, SUNDAY)
        assertEquals(listOf(SATURDAY, SUNDAY), record.days.map { it.day })
        assertEquals(listOf(2, 0), record.days.map { it.handPages })
        assertEquals(setOf(1, 2, 3), record.khatma?.read)
    }

    @Test
    fun aDayLivedTwiceOnATripIsTheLaterOne() {
        val record = reading().minutes(SUNDAY, 5).minutes(SATURDAY, 5)
        assertEquals(listOf(SUNDAY), record.days.map { it.day })
        assertEquals(SUNDAY, record.today(SATURDAY))
        // A clock set far back is no trip.
        assertEquals(SATURDAY - 9, record.today(SATURDAY - 9))
    }

    @Test
    fun aPeriodIsComparedWithTheSamePartOfTheOneBefore() {
        val record =
            reading(from = SATURDAY - 14)
                .minutes(SATURDAY - 7, 10)
                .minutes(SATURDAY - 2, 50)
                .minutes(SUNDAY, 12)
        val week = record.week(WirdKind.READING, SUNDAY)
        assertEquals(10, week.before)
        assertTrue(week.earlier)
        assertEquals(60, record.week(WirdKind.READING, SUNDAY, ago = 1).total)
        // A wird that began after the reading did has no week before it.
        val tafsir = record.after(WirdCommand.Goal(WirdKind.TAFSIR, WirdUnit.MINUTES, List(7) { 10 }), SUNDAY)
        assertNull(tafsir.week(WirdKind.TAFSIR, SUNDAY).before)
    }

    @Test
    fun monthsAndYearsFollowTheCalendar() {
        val record = reading().minutes(SUNDAY, 30)
        val month = wirdProgress(record, WirdKind.READING, WirdSpan.MONTH, 0, SUNDAY)
        // December 2026 begins on 20788.
        assertEquals(20_788 to 31, month.first to month.bars.size)
        val year = wirdProgress(record, WirdKind.READING, WirdSpan.YEAR, 0, SUNDAY)
        assertEquals(12, year.bars.size)
        assertEquals(30, year.bars.last().value)
        // February of a leap year.
        assertEquals(29, wirdProgress(record, WirdKind.READING, WirdSpan.MONTH, 34, SUNDAY).bars.size)
        for (day in -200_000..200_000 step 13) assertTrue(day in firstOf(monthOf(day)) until firstOf(monthOf(day) + 1))
    }

    @Test
    fun ramadanIsFoundAndKeptWhileItLasts() {
        // 1 Ramadan 1448 is 8 February 2027.
        assertEquals(20_857..20_885, nextRamadan(SUNDAY))
        assertEquals(20_857, nextRamadan(20_885).first)
        assertEquals(20_857 + 354, nextRamadan(20_887).first)
    }

    @Test
    fun theKhatmaIsExpectedAtTheReadersOwnPace() {
        var record = khatma(WirdKhatmaPlan(rate = 20))
        assertEquals(SATURDAY + 30, khatmaView(record, SATURDAY)?.expected)
        for (day in 0..9) record = record.pages(SATURDAY + day, day * 10 + 1..day * 10 + 10)
        assertEquals(SATURDAY + 60, khatmaView(record, SATURDAY + 10)?.expected)
        assertNull(khatmaView(record, SATURDAY + 60)?.expected)
    }

    @Test
    fun theRecordComesBackAsItWasStoredAndDamageIsRepaired() {
        val record = khatma(at = 50).pages(SATURDAY, 50..60).add(SATURDAY, 3).after(WirdCommand.Pause(), SUNDAY)
        assertEquals(record, decodeWird(encodeWird(record)))
        assertNull(decodeWird("[]"))
        val goal = """{"from":5,"unit":"hours","amounts":[900]}"""
        val odd = """{"new":1,"reading":[$goal],"khatma":{"from":1,"read":"1-3,9"}}"""
        val read = assertNotNull(decodeWird(odd))
        assertEquals(WirdGoal(5, WirdUnit.MINUTES, listOf(600, 0, 0, 0, 0, 0, 0)), read.reading.single())
        assertEquals(setOf(1, 2, 3, 9), read.khatma?.read)
    }

    @Test
    fun aKhatmaGoesOnFromItsPageOnlyWhileItIsUnderWay() {
        val khatma = khatma(from = SATURDAY + 1, today = SATURDAY, at = 583)
        assertNull(khatma.khatmaPage(SATURDAY))
        assertEquals(583, khatma.khatmaPage(SUNDAY))
        assertEquals(583, khatma.after(WirdCommand.Pause(), SUNDAY).khatmaPage(SUNDAY))
        assertEquals(585, khatma.pages(SUNDAY, 583..584).khatmaPage(SUNDAY))
        assertNull(khatma.pages(SUNDAY, 583..604).khatmaPage(SUNDAY))
        assertNull(khatma.after(WirdCommand.End(WirdKind.KHATMA), SUNDAY).khatmaPage(SUNDAY))
    }

    @Test
    fun aSurahIsAskedForOnItsDaysAndIsDoneWhenItsPagesAreRead() {
        val before = WirdRecord().after(WirdCommand.Surah(KAHF, setOf(5)), SATURDAY)
        assertTrue(wirdOn(before, SATURDAY, SATURDAY).stands.isEmpty())
        assertEquals(
            listOf(WirdLater(WirdKind.SURAH, FRIDAY, listOf(5), KAHF)),
            wirdAgenda(before, SATURDAY, SATURDAY).later,
        )
        val half = before.pages(FRIDAY, 293..300)
        assertEquals(8, half.stand(WirdKind.SURAH, FRIDAY).value)
        assertEquals(301, half.surahPage(KAHF, FRIDAY))
        assertEquals(WirdState.MISSED, half.stand(WirdKind.SURAH, FRIDAY, FRIDAY + 1).state)
        // A page turned too soon is not asked for again.
        val whole = half.pages(FRIDAY, 302..304)
        assertTrue(wirdOn(whole, FRIDAY, FRIDAY).done)
        // The pages of a day are forgotten with the next one, and the surah is not.
        assertEquals(WirdState.DONE, whole.pages(FRIDAY + 1, 1..1).stand(WirdKind.SURAH, FRIDAY, FRIDAY + 1).state)
        assertEquals(1, wirdProgress(whole, WirdKind.SURAH, WirdSpan.WEEK, 0, FRIDAY, KAHF).done)
        val given = whole.after(WirdCommand.Surah(KAHF, emptySet()), FRIDAY + 1)
        assertTrue(wirdAgenda(given, FRIDAY + 1, FRIDAY + 1).later.isEmpty())
    }

    @Test
    fun aSurahMarkedByHandAddsNoPagesAndCanBeUndone() {
        val before =
            reading(
                unit = WirdUnit.PAGES,
                amounts = List(7) { 2 },
            ).after(WirdCommand.Surah(MULK, (0..6).toSet()), SATURDAY)
        val rest = assertNotNull(before.toComplete(SATURDAY))
        assertEquals(WirdCommand.Add(SATURDAY, pages = 2, surahs = listOf(MULK)), rest)
        val done = before.after(rest, SATURDAY)
        assertTrue(wirdOn(done, SATURDAY, SATURDAY).done)
        assertEquals(2, done.days.single().allPages)
        assertEquals(WirdState.DUE, done.after(rest.undone(), SATURDAY).stand(WirdKind.SURAH, SATURDAY).state)
    }

    @Test
    fun aSurahBegunAndGivenUpTheSameDayLeavesNothing() {
        val record = WirdRecord().after(WirdCommand.Surah(MULK, setOf(1)), SATURDAY)
        assertEquals(record, record.after(WirdCommand.Surah(200, setOf(1)), SATURDAY))
        assertEquals(WirdRecord(), record.after(WirdCommand.Surah(MULK, emptySet()), SATURDAY))
        assertEquals(record, decodeWird(encodeWird(record)))
    }

    @Test
    fun aKhatmaOfAPartOfTheMushafIsFinishedWithItsLastPageAndIsNoKhatmaOfIt() {
        // Juz Amma: twenty-three pages in a week.
        val plan = WirdKhatmaPlan(end = SATURDAY + 6)
        val record = WirdRecord().after(WirdCommand.Khatma(plan, SATURDAY, 1, 582, 604), SATURDAY)
        assertEquals(4, record.stand(WirdKind.KHATMA, SATURDAY).target)
        assertEquals(582, record.khatmaPage(SATURDAY))
        val done = record.pages(SATURDAY, 1..4).pages(SATURDAY, 582..604)
        assertEquals(SATURDAY, done.khatma?.finished)
        assertEquals(23, done.days.single().khatma)
        assertEquals(0, done.khatmasDone)
        // One page is a plan too, and what is outside of the mushaf is none.
        val page = WirdRecord().after(WirdCommand.Khatma(plan, SATURDAY, 9, 700, 900), SATURDAY).khatma
        assertEquals(604..604, page?.run { first..last })
    }

    @Test
    fun everyTemplateBeginsWhatItSaysAndIsThenKnown() {
        for (offer in WirdRecord().offers(SATURDAY)) {
            val outlook = assertNotNull(wirdOutlook(WirdRecord(), offer.command, SATURDAY))
            val after = WirdRecord().after(offer.command, SATURDAY)
            val stands = wirdOn(after, outlook.from, SATURDAY).stands
            assertEquals(outlook.target, stands.single().target, offer.template.name)
            assertEquals(offer.kind, stands.single().kind)
            assertTrue(after.offers(SATURDAY).first { it.template == offer.template }.set, offer.template.name)
        }
    }

    @Test
    fun aKhatmaPutInPlaceOfOneReadTodayLeavesNothingOfItToRead() {
        val juz = WirdCommand.Khatma(WirdKhatmaPlan(rate = 1), SUNDAY, 582, 582, 604)
        val part = khatma().pages(SATURDAY, 1..20).pages(SUNDAY, 21..25).after(juz, SUNDAY)
        assertNull(part.toComplete(SUNDAY))
        assertEquals(SUNDAY + 1, part.khatma?.from)
        // Another first page for the one to come takes nothing from today, and today has no part in its days.
        val moved = part.after(WirdCommand.Plan(WirdKhatmaPlan(rate = 1), at = 583), SUNDAY)
        assertEquals(5, moved.days.last().khatma)
        assertEquals(SUNDAY + 23, wirdOutlook(part, WirdCommand.Plan(WirdKhatmaPlan(rate = 1)), SUNDAY)?.end)
        // A portion that was read stays read.
        val whole = khatma().pages(SATURDAY, 1..20).pages(SUNDAY, 21..40).after(juz, SUNDAY)
        assertTrue(wirdOn(whole, SUNDAY, SUNDAY).done)
        // So does the day a khatma was finished on, when it was ended before the new one was begun.
        val ended = khatma(at = 604).pages(SATURDAY, 604..604).after(WirdCommand.End(WirdKind.KHATMA), SATURDAY)
        assertTrue(wirdOn(ended.after(juz.copy(from = SATURDAY), SATURDAY), SATURDAY, SATURDAY).done)
    }

    @Test
    fun aKhatmaWithADayToFinishByIsReadOnADayOfReading() {
        val outlook =
            assertNotNull(
                wirdOutlook(
                    WirdRecord(),
                    WirdCommand.Khatma(WirdKhatmaPlan(end = SATURDAY, weekdays = setOf(5)), SATURDAY),
                    SATURDAY,
                ),
            )
        assertEquals(FRIDAY to FRIDAY, outlook.from to outlook.end)
        assertEquals(1, outlook.days)
        // Nothing is read on the Sunday it was to end by: the Saturday before is the last day of it.
        val saturdays = WirdKhatmaPlan(end = SUNDAY + 7, weekdays = setOf(6))
        for (first in listOf(603, 1)) {
            val ends = wirdOutlook(WirdRecord(), WirdCommand.Khatma(saturdays, SATURDAY, first, first, 604), SATURDAY)
            assertEquals(SATURDAY + 7, ends?.end, "from page $first")
        }
    }

    @Test
    fun aKhatmaOfFewerPagesThanDaysEndsWithItsPages() {
        fun end(first: Int) =
            wirdOutlook(
                WirdRecord(),
                WirdCommand.Khatma(WirdKhatmaPlan(end = SATURDAY + 29), SATURDAY, first, first, 604),
                SATURDAY,
            )?.end
        assertEquals(SATURDAY, end(604))
        assertEquals(SATURDAY + 28, end(576))
        // A page more than the days: two on the first of them, and the day that was planned stands.
        assertEquals(SATURDAY + 29, end(574))
        // What was read today can make its portion larger than those to come, which are still a page each.
        val read = khatma(at = 575).pages(SATURDAY, 575..594)
        val outlook = wirdOutlook(read, WirdCommand.Plan(WirdKhatmaPlan(end = SATURDAY + 14)), SATURDAY)
        assertEquals(SATURDAY + 10, outlook?.end)
    }

    @Test
    fun aTemplateIsKnownForWhatItSaysAndNoLongerForAnotherDay() {
        fun WirdRecord.has(
            template: WirdTemplate,
            day: Int,
        ) = offers(day).any { it.template == template && it.set }
        val month =
            WirdRecord().run {
                after(
                    offers(SATURDAY).first { it.template == WirdTemplate.MONTH }.command,
                    SATURDAY,
                )
            }
        assertTrue(month.has(WirdTemplate.MONTH, SATURDAY + 9))
        val again = khatma().run { after(offers(SUNDAY).first { it.template == WirdTemplate.MONTH }.command, SUNDAY) }
        assertTrue(again.has(WirdTemplate.MONTH, SUNDAY + 1))
        assertTrue(!WirdRecord().after(WirdCommand.Surah(KAHF, setOf(1)), SATURDAY).has(WirdTemplate.KAHF, SATURDAY))
        assertTrue(!khatma(WirdKhatmaPlan(rate = 2, weekdays = setOf(5))).has(WirdTemplate.YEAR, SATURDAY))
    }

    @Test
    fun ramadanIsOfferedWhileThereIsTimeForItAndToWhoIsInNoKhatma() {
        val days = nextRamadan(SATURDAY)

        fun WirdRecord.offered(day: Int) = offers(day).any { it.template == WirdTemplate.RAMADAN }
        assertEquals(
            listOf(false, true, true, false),
            listOf(days.first - 61, days.first - 60, days.first + 5, days.last - 3).map { WirdRecord().offered(it) },
        )
        assertTrue(!khatma(from = days.first - 30).offered(days.first + 1))
        // Who finished one today begins the next tomorrow, when too few days are left.
        assertTrue(WirdRecord().offered(days.last - 9))
        assertTrue(!khatma(from = days.last - 9, at = 604).pages(days.last - 9, 604..604).offered(days.last - 9))
        val its =
            WirdRecord().run {
                after(offers(days.first).first { it.template == WirdTemplate.RAMADAN }.command, days.first)
            }
        assertTrue(its.offers(days.last).first { it.template == WirdTemplate.RAMADAN }.set)
    }

    @Test
    fun theFirstSurahOfTheDayIsOneStillToRead() {
        val both =
            setOf(
                KAHF,
                MULK,
            ).fold(WirdRecord()) { all, surah -> all.after(WirdCommand.Surah(surah, setOf(5)), SATURDAY) }
        val read = both.after(WirdCommand.Add(FRIDAY, surahs = listOf(KAHF)), FRIDAY)
        assertEquals(MULK, wirdOn(read, FRIDAY, FRIDAY).main?.surah)
    }

    @Test
    fun anOutlookCountsWhatWasReadTodayOnceAndWaitsForTheEndOfAPause() {
        val record = khatma(WirdKhatmaPlan(rate = 10)).pages(SATURDAY, 1..21).pages(SATURDAY, 22..40)
        val same = WirdCommand.Plan(WirdKhatmaPlan(rate = 10))
        // 564 pages from tomorrow on.
        assertEquals(SATURDAY + 57, wirdOutlook(record, same, SATURDAY)?.end)
        val paused = record.after(WirdCommand.Pause(3), SATURDAY)
        assertEquals(SATURDAY + 3, wirdOutlook(paused, same, SATURDAY)?.from)
        // The day to finish by is over before the pause: it ends as soon as the pages can be read after it.
        val late = assertNotNull(wirdOutlook(paused, WirdCommand.Plan(WirdKhatmaPlan(end = SATURDAY + 1)), SATURDAY))
        assertTrue(assertNotNull(late.end) >= late.from && assertNotNull(late.days) > 0)
        // A week is left of it: twice the 8 pages a day in it, and 8 again after it, for 269 pages.
        val plan = WirdKhatmaPlan(end = SATURDAY + 35)
        val long = WirdRecord().after(WirdCommand.Khatma(plan, SATURDAY, 336, 336, 604), SATURDAY)
        val short = long.after(WirdCommand.Pause(29), SATURDAY)
        assertEquals(SATURDAY + 55, wirdOutlook(short, WirdCommand.Plan(plan), SATURDAY)?.end)
    }

    @Test
    fun aTemplateKeepsThePlaceOfTheKhatmaUnderWay() {
        val record = khatma().pages(SATURDAY, 1..20)
        val offers = record.offers(SUNDAY)
        val command = offers.first { it.template == WirdTemplate.PRAYERS }.command
        val outlook = assertNotNull(wirdOutlook(record, command, SUNDAY))
        assertEquals(21, outlook.at)
        assertEquals(SUNDAY + 58, outlook.end)
        assertEquals(2, outlook.prayer)
        assertTrue(outlook.changes && !outlook.drops)
        // Another part of the mushaf is another khatma, and the place in this one goes.
        val juz = record.khatmaCommand(WirdKhatmaPlan(rate = 1), SUNDAY, 582, 604)
        assertTrue(assertNotNull(wirdOutlook(record, juz, SUNDAY)).drops)
        // Also of one read further on, whose first pages are still to come.
        val ahead = khatma().pages(SATURDAY, 5..10)
        assertTrue(assertNotNull(wirdOutlook(ahead, juz, SUNDAY)).drops)
    }
}

private const val KAHF = 18
private const val MULK = 67
private const val FRIDAY = SATURDAY + 6
