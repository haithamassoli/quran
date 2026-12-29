package com.haithamassoli.aywabayan.core.progress

import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzState
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.KEPT_DAYS
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.decodeHifz
import com.haithamassoli.aywabayan.core.hifz.encodeHifz
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdFinished
import com.haithamassoli.aywabayan.core.wird.WirdKhatma
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.erased
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 2026-12-19, the first day of a week here. */
private const val SATURDAY = 20_806

private fun WirdRecord.goal(
    kind: WirdKind,
    from: Int = SATURDAY,
) = after(WirdCommand.Goal(kind, WirdUnit.MINUTES, List(7) { 10 }), from)

private fun WirdRecord.read(
    day: Int,
    minutes: Int = 0,
    tafsir: Int = 0,
) = after(WirdCommand.Add(day, minutes = minutes, tafsir = tafsir), day)

private fun known(
    juz: Int,
    since: Int?,
) = MushafUnits.ofJuz(juz).map { HifzUnit(it.id, it.firstAyah, it.lastAyah, HifzState(since = since)) }

class ProgressTest {
    @Test
    fun aDayIsKeptWithEveryWirdOfItDoneAndTodayIsNotMissedYet() {
        val record =
            WirdRecord()
                .goal(WirdKind.READING)
                .goal(WirdKind.TAFSIR)
                .read(SATURDAY, minutes = 10, tafsir = 10)
                .read(SATURDAY + 1, minutes = 10)
                .read(SATURDAY + 3, minutes = 10)
        val today = progressFigures(record, HifzRecord(), ProgressSpan.WEEK, SATURDAY + 3)
        // Sunday lacks its tafsir and Monday both; today still waits for its tafsir.
        assertEquals(1 to 3, today.done to today.asked)
        assertNull(today.commitment)
        assertEquals(40, today.minutes)

        val later = progressFigures(record, HifzRecord(), ProgressSpan.ALL, SATURDAY + 7)
        assertEquals(1 to 7, later.done to later.asked)
        assertEquals(14, later.commitment)
    }

    @Test
    fun theDaysRecitedAreNotToldOnceTheRecordHasDroppedSomeOfThem() {
        val today = SATURDAY + 100
        val full = HifzRecord(active = (today - KEPT_DAYS + 1..today).toList())
        val before = WirdRecord().goal(WirdKind.READING, from = today - KEPT_DAYS - 50)
        assertNull(progressFigures(before, full, ProgressSpan.ALL, today).recited)
        assertEquals(3, progressFigures(before, full, ProgressSpan.WEEK, today).recited)
        // The first day that is left is not the first there was.
        assertNull(progressFigures(WirdRecord(), full, ProgressSpan.ALL, today).recited)
    }

    @Test
    fun readingIsNoFigureForWhoOnlyMemorizes() {
        val figures = progressFigures(WirdRecord(), HifzRecord(active = listOf(SATURDAY)), ProgressSpan.WEEK, SATURDAY)
        assertNull(figures.minutes)
        assertNull(figures.pages)
        assertEquals(1, figures.recited)
    }

    @Test
    fun whatHasNoMinuteOrNoPageIsStillReading() {
        fun of(day: WirdDay) =
            progressFigures(WirdRecord(days = listOf(day)), HifzRecord(), ProgressSpan.WEEK, SATURDAY)
        val short = of(WirdDay(SATURDAY, seconds = 30, pages = 1))
        assertEquals(0 to 1, short.minutes to short.pages)
        assertTrue(short.read)
        assertTrue(of(WirdDay(SATURDAY, handSurahs = setOf(18))).read)
        assertFalse(of(WirdDay(SATURDAY - 7, seconds = 600, pages = 4)).read)
    }

    @Test
    fun aDayThatCannotBeDoesNotHoldUpTheFigures() {
        val hifz = HifzRecord(active = listOf(Int.MIN_VALUE, SATURDAY))
        val wird = WirdRecord(days = listOf(WirdDay(Int.MIN_VALUE, seconds = 60), WirdDay(SATURDAY, seconds = 120)))
        val figures = progressFigures(wird, hifz, ProgressSpan.ALL, SATURDAY)
        assertEquals(2, figures.minutes)
        assertEquals(1, figures.recited)
    }

    @Test
    fun aWirdBegunOnADayTakesNothingFromHowTheOthersWent() {
        val record = WirdRecord().goal(WirdKind.READING, from = SATURDAY - 7).goal(WirdKind.TAFSIR)
        val missed = progressFigures(record, HifzRecord(), ProgressSpan.WEEK, SATURDAY + 1)
        assertEquals(0 to 1, missed.done to missed.asked)
        val done = progressFigures(record.read(SATURDAY, minutes = 10), HifzRecord(), ProgressSpan.WEEK, SATURDAY + 1)
        assertEquals(1 to 1, done.done to done.asked)
    }

    @Test
    fun aDayOfActivityCountsReadingAndRecitingTogether() {
        val today = SATURDAY + 4
        val record =
            WirdRecord()
                .goal(WirdKind.READING)
                .read(SATURDAY, minutes = 3)
                .read(SATURDAY + 1, minutes = 5, tafsir = 5)
                .read(SATURDAY + 2, minutes = 40)
                .after(WirdCommand.Add(SATURDAY + 4, surahs = listOf(18)), SATURDAY + 4)
        val days = activeDays(record, HifzRecord(active = listOf(SATURDAY + 1, SATURDAY + 2, SATURDAY + 3)), 2, today)
        assertEquals(SATURDAY - 7, days.first().day)
        assertEquals(today, days.last().day)
        assertEquals(listOf(1, 3, 3, 1, 1), days.takeLast(5).map { it.level })
        assertTrue(days.take(7).all { it.level == 0 && !it.recited })
    }

    @Test
    fun milestonesAreWholeKhatmasAndWhatWasMemorizedInTheApp() {
        val wird =
            WirdRecord(
                khatmas =
                    listOf(
                        WirdFinished(SATURDAY - 90, SATURDAY - 60, 604),
                        WirdFinished(SATURDAY - 59, SATURDAY - 50, 20),
                    ),
                khatma = WirdKhatma(SATURDAY - 40, read = (1..604).toSet(), finished = SATURDAY),
            )
        val unfinished = known(29, SATURDAY - 2).dropLast(1)
        val juz = known(30, SATURDAY - 20).dropLast(1) + known(30, SATURDAY - 10).last()
        val hifz = HifzRecord(units = known(1, since = null) + unfinished + juz)
        assertEquals(
            listOf(
                Milestone(MilestoneKind.KHATMA, SATURDAY, 2),
                Milestone(MilestoneKind.JUZ, SATURDAY - 10, 30),
                Milestone(MilestoneKind.KHATMA, SATURDAY - 60, 1),
            ),
            milestones(wird, hifz),
        )
        val all = HifzRecord(units = (1..29).flatMap { known(it, since = null) } + juz)
        assertEquals(
            listOf(Milestone(MilestoneKind.QURAN, SATURDAY - 10), Milestone(MilestoneKind.JUZ, SATURDAY - 10, 30)),
            milestones(WirdRecord(), all),
        )
    }

    @Test
    fun thereIsNothingToShowBeforeTheReaderBegins() {
        assertFalse(hasProgress(WirdRecord(), HifzRecord()))
        val erased = WirdRecord(days = listOf(WirdDay(SATURDAY, seconds = 60, taps = WirdTaps(pages = 1)))).erased()
        assertFalse(hasProgress(erased, HifzRecord()))
        assertTrue(hasProgress(WirdRecord().goal(WirdKind.READING), HifzRecord()))
        assertTrue(hasProgress(WirdRecord(), HifzRecord(started = true)))
    }

    @Test
    fun aReportTellsWhatWasDoneInItsDaysAndHidesTheCountsOfWhoHidesThem() {
        val wird = WirdRecord().goal(WirdKind.READING).read(SATURDAY, minutes = 10).read(SATURDAY + 2, minutes = 4)
        val hifz = HifzRecord(started = true, units = known(30, SATURDAY + 1) + known(29, SATURDAY - 40))
        // On the next Saturday it is still about the days before it.
        assertEquals(SATURDAY + 1, progressReport(wird, hifz, ProgressSpan.WEEK, SATURDAY + 7).from)
        val week = progressReport(wird, hifz, ProgressSpan.WEEK, SATURDAY + 3)
        assertEquals(listOf(SATURDAY, SATURDAY + 2), week.days.map { it.day })
        assertEquals(SATURDAY + 3, week.to)
        val memorized = assertNotNull(week.hifz)
        assertEquals(43, memorized.known)
        assertEquals(23, memorized.learned)
        assertTrue(memorized.more && memorized.places.all { it.surah in 78..114 })
        assertTrue(progressReport(wird, hifz, ProgressSpan.YEAR, SATURDAY + 3).days.isEmpty())

        val quiet =
            progressReport(wird, hifz.copy(plan = hifz.plan.copy(quiet = true)), ProgressSpan.WEEK, SATURDAY + 3)
        assertNull(quiet.figures.recited)
        assertNull(quiet.hifz?.known)
        assertNull(quiet.hifz?.learned)
        assertEquals(memorized.places, quiet.hifz?.places)
        assertNull(progressReport(wird, HifzRecord(), ProgressSpan.WEEK, SATURDAY).hifz)
        assertNull(progressReport(wird, HifzRecord(started = true), ProgressSpan.WEEK, SATURDAY).hifz)
        // «الملك» was begun before the week, and this week only went on.
        val page = known(29, SATURDAY - 9).first()
        val half = page.copy(to = page.from + 3)
        val whole = page.copy(before = half, base = page.base.copy(since = SATURDAY + 1))
        val went =
            progressReport(
                wird,
                HifzRecord(started = true, units = listOf(whole)),
                ProgressSpan.WEEK,
                SATURDAY + 3,
            )
        assertEquals(
            half.to + 1 to page.to,
            went.hifz
                ?.places
                ?.single()
                ?.run { from to to },
        )
    }

    @Test
    fun aReviewLeavesWhatWasMemorizedInTheDaysOfAReport() {
        val unit = MushafUnits.ofPage(3).first()

        fun HifzRecord.recite(
            day: Int,
            ayahs: IntRange,
        ): HifzRecord {
            val at = day * 86_400_000L
            val recitation = HifzRecitation(unit.id, at, HifzStrength.STRONG, from = ayahs.first, to = ayahs.last)
            return after(HifzCommand.Recite(listOf(recitation)), day)
        }

        fun HifzRecord.places() =
            progressReport(WirdRecord(), this, ProgressSpan.WEEK, SATURDAY + 9).hifz?.places?.map { it.from to it.to }
        val begun = HifzRecord().after(HifzCommand.Begin(HifzPlan(newLines = 3), emptyList()), SATURDAY)
        val week = listOf(10 to 16)
        // Six to nine before the week, the others in two lessons of it, and all of them recited again.
        val lessons = begun.recite(SATURDAY, 6..9).recite(SATURDAY + 4, 10..12).recite(SATURDAY + 6, 13..16)
        assertEquals(week, lessons.places())
        assertEquals(week, lessons.recite(SATURDAY + 9, 6..16).places())

        // A record from before the app kept the days of its lessons.
        fun HifzUnit.old(): HifzUnit = copy(learned = emptyList(), before = before?.old())
        val old = begun.recite(SATURDAY, 6..9).recite(SATURDAY + 4, 10..16).run { copy(units = units.map { it.old() }) }
        assertEquals(week, old.places())
        assertEquals(week, old.recite(SATURDAY + 9, 6..16).places())
        // Known before the app is not memorized in it.
        val told = begun.after(HifzCommand.Know(listOf(HifzKnown(unit.id, from = 6, to = 9))), SATURDAY + 3)
        assertEquals(week, told.recite(SATURDAY + 5, 10..16).recite(SATURDAY + 8, 6..16).places())
        val all = HifzCommand.Know(listOf(HifzKnown(unit.id)))
        assertEquals(week, begun.recite(SATURDAY + 5, 10..16).after(all, SATURDAY + 6).places())
        // Days of ayahs the page does not have, as a broken backup could hold, are left out.
        val broken = encodeHifz(lessons).replace("\"to\":12}", "\"to\":${Int.MAX_VALUE}}")
        val lessonsLeft = assertNotNull(decodeHifz(broken)).units.single().learned
        assertEquals(listOf(6 to 9, 13 to 16), lessonsLeft.map { it.from to it.to })
    }

    @Test
    fun aReportWithoutAFigureSaysNothing() {
        val quiet = HifzRecord(HifzPlan(quiet = true), known(29, null).take(1), started = true)
        val seconds = WirdRecord().goal(WirdKind.READING).after(WirdCommand.Read(SATURDAY, seconds = 20), SATURDAY)
        val report = progressReport(seconds, quiet, ProgressSpan.WEEK, SATURDAY)
        assertNull(report.hifz)
        assertFalse(report.figures.read)
        assertTrue(report.days.isEmpty())
        // What was recited is said without its days.
        val recited = progressReport(seconds, quiet.copy(active = listOf(SATURDAY)), ProgressSpan.MONTH, SATURDAY)
        assertEquals(true to null, recited.hifz?.recited to recited.figures.recited)
    }
}
