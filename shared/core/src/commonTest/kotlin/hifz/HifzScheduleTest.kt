package com.haithamassoli.aywabayan.core.hifz

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val SUNDAY = 20_807

private fun juzs(
    range: IntRange,
    strength: HifzStrength = HifzStrength.STRONG,
) = range.flatMap(MushafUnits::ofJuz).map { HifzKnown(it.id, strength) }

private fun begun(
    plan: HifzPlan,
    known: List<HifzKnown> = emptyList(),
    today: Int = SUNDAY,
) = HifzRecord().after(HifzCommand.Begin(plan, known), today)

private fun HifzRecord.items() = day!!.items

private fun HifzRecord.recite(
    item: HifzItem,
    today: Int,
    grade: HifzStrength = HifzStrength.STRONG,
    at: Long = today * 100_000L + item.unit,
) = after(HifzCommand.Recite(listOf(HifzRecitation(item.unit, at, grade, from = item.from, to = item.to))), today)

private fun HifzRecord.reciteAll(
    today: Int,
    grade: HifzStrength = HifzStrength.STRONG,
) = items().filter { !it.done }.fold(this) { record, item -> record.recite(item, today, grade) }

class HifzScheduleTest {
    @Test
    fun theDayOfTheTestsIsASunday() {
        // 2026-12-20, as every weekday below counts from it.
        assertEquals(0, (SUNDAY + 4).mod(7))
    }

    @Test
    fun aFullRoundLeavesNoPageOutAndKeepsItsLength() {
        var record = begun(HifzPlan(HifzPath.MAINTAIN, cycle = 30), juzs(1..30))
        val seen = mutableSetOf<Int>()
        for (day in SUNDAY until SUNDAY + 32) {
            record = record.on(day)
            seen += record.items().map { it.unit }
            record = record.reciteAll(day)
        }
        assertEquals(MushafUnits.all.size, seen.size)
        assertEquals(30, hifzView(record, SUNDAY + 31).totals.roundDays)
    }

    @Test
    fun aRoundWithBadDaysAndMissedDaysStillReachesEveryPage() {
        val random = Random(7)
        var record = begun(HifzPlan(HifzPath.MAINTAIN, minutes = 40), juzs(1..30))
        val last = IntArray(MushafUnits.all.size) { SUNDAY }
        var longest = 0
        for (day in SUNDAY until SUNDAY + 200) {
            if (random.nextInt(5) == 0) continue
            record = record.on(day)
            for (item in record.items()) {
                longest = maxOf(longest, day - last[item.unit])
                last[item.unit] = day
                record =
                    record.recite(item, day, if (random.nextInt(6) == 0) HifzStrength.WEAK else HifzStrength.STRONG)
            }
        }
        longest = maxOf(longest, last.maxOf { SUNDAY + 199 - it })
        assertTrue(longest < 75, "a unit waited $longest days")
    }

    @Test
    fun missedDaysDoNotGrowThePortion() {
        val record = begun(HifzPlan(HifzPath.CONTINUE, minutes = 20), juzs(1..10)).reciteAll(SUNDAY)
        val before = record.on(SUNDAY + 1).items().sumOf { it.lines }
        val after = record.on(SUNDAY + 90).items().sumOf { it.lines }
        assertTrue(after <= before + PAGE_LINES, "$before lines, then $after")
        assertTrue(after <= record.linesIn(20) + PAGE_LINES)
    }

    @Test
    fun anUnfinishedRoundGoesOnFromWhereItStopped() {
        val record = begun(HifzPlan(HifzPath.MAINTAIN, minutes = 20), juzs(1..5))
        val (first, second) = record.items()
        val next = record.recite(first, SUNDAY).on(SUNDAY + 1)
        assertEquals(second.unit, next.items().first().unit)
    }

    @Test
    fun aLessonNotRecitedIsNotMemorized() {
        val plan = HifzPlan(newLines = 7, start = 2)
        val lesson = begun(plan).items().single()
        assertEquals(HifzPart.NEW, lesson.part)
        assertEquals(2, MushafUnits.all[lesson.unit].page)
        val tomorrow = begun(plan).on(SUNDAY + 1)
        assertEquals(lesson, tomorrow.items().single())
        assertTrue(tomorrow.units.isEmpty())
    }

    @Test
    fun aLessonIsReviewedTheNextDayAndThenLessOften() {
        var record = begun(HifzPlan(newLines = 15, start = 3)).reciteAll(SUNDAY)
        val unit = record.units.single().id
        // The next lessons would share the days with it.
        record = record.after(HifzCommand.Plan(record.plan.copy(newLines = 0)), SUNDAY)
        val days =
            (SUNDAY + 1..SUNDAY + 70).filter { day ->
                record = record.on(day)
                val due = record.items().any { it.unit == unit && it.part == HifzPart.RECENT }
                if (due) record = record.reciteAll(day)
                due
            }
        assertEquals(listOf(1, 3, 7, 14, 28, 58), days.map { it - SUNDAY })
    }

    @Test
    fun halfAPageIsContinuedByTheNextLesson() {
        val record = begun(HifzPlan(newLines = 7, start = 3)).reciteAll(SUNDAY)
        val first = record.units.single()
        val next = record.on(SUNDAY + 1).items().single { it.part == HifzPart.NEW }
        assertEquals(first.id, next.unit)
        assertEquals(first.to + 1, next.from)
        val whole =
            record
                .on(SUNDAY + 1)
                .recite(next, SUNDAY + 1)
                .units
                .single()
        assertEquals(MushafUnits.all[first.id].ayahs, whole.from..whole.to)
    }

    @Test
    fun fromTheEndTheSurahsComeOneByOne() {
        var record = begun(HifzPlan(newLines = 3, order = HifzOrder.BACKWARD))
        val surahs =
            (0 until 4).map { n ->
                record = record.on(SUNDAY + n)
                val lesson = record.items().first { it.part == HifzPart.NEW }
                record = record.reciteAll(SUNDAY + n)
                MushafUnits.all[lesson.unit].surah
            }
        assertEquals(listOf(114, 113, 112, 111), surahs)
    }

    @Test
    fun whatWentWrongComesBackAndLeavesWhenRepaired() {
        var record = begun(HifzPlan(HifzPath.CONTINUE, minutes = 10), juzs(1..2))
        val item = record.items().first()
        record = record.recite(item, SUNDAY, HifzStrength.LOST)
        val again = record.on(SUNDAY + 1).items().single { it.unit == item.unit }
        assertEquals(HifzPart.WEAK, again.part)
        for (day in SUNDAY + 1..SUNDAY + 40) {
            record = record.on(day).reciteAll(day)
        }
        assertEquals(
            0,
            record.units
                .first { it.id == item.unit }
                .state.weak,
        )
    }

    @Test
    fun aCorrectedRecitationIsWorkedOutAgain() {
        val record = begun(HifzPlan(HifzPath.CONTINUE), juzs(1..1))
        val item = record.items().first()
        val wrong = record.recite(item, SUNDAY, HifzStrength.LOST, at = 5)
        assertEquals(
            1,
            wrong.units
                .first { it.id == item.unit }
                .state.weak,
        )
        val right = wrong.recite(item, SUNDAY, HifzStrength.STRONG, at = 5).units.first { it.id == item.unit }
        assertEquals(0, right.state.weak)
        assertEquals(1, right.results.size)
    }

    @Test
    fun correctingAnEarlierRecitationDoesNotTickOffToday() {
        val known = MushafUnits.ofPage(5).map { HifzKnown(it.id, HifzStrength.STRONG) }
        val record = begun(HifzPlan(), known)
        val first = record.recite(record.items().single(), SUNDAY, HifzStrength.WEAK, at = 5)
        val later = first.on(SUNDAY + 7)
        val corrected = later.recite(later.items().single(), SUNDAY + 7, HifzStrength.FAIR, at = 5)
        assertEquals(false, corrected.items().single().done)
        assertEquals(
            SUNDAY,
            corrected.units
                .single()
                .state.last,
        )
    }

    @Test
    fun hidingTheCountsAddsNothingToAFinishedDay() {
        val record = begun(HifzPlan(), juzs(1..2))
        // Faster than the plan supposed, so the same minutes would hold more pages now.
        val done =
            record.items().fold(record) { day, item ->
                val recitation = HifzRecitation(item.unit, item.unit.toLong(), HifzStrength.STRONG)
                day.after(HifzCommand.Recite(listOf(recitation), seconds = 45), SUNDAY)
            }
        val quiet = done.after(HifzCommand.Plan(done.plan.copy(quiet = true)), SUNDAY)
        assertEquals(done.items(), quiet.items())
    }

    @Test
    fun aLessonCorrectedToForgottenIsALessonAgain() {
        val record = begun(HifzPlan(newLines = 15, start = 3))
        val item = record.items().single()
        val learned = record.recite(item, SUNDAY, at = 5)
        assertTrue(learned.items().single().done)
        val again = learned.recite(item, SUNDAY, HifzStrength.LOST, at = 5)
        assertTrue(again.units.isEmpty())
        assertEquals(false, again.items().single().done)
    }

    @Test
    fun aReturningReaderRepairsTheNearestFirst() {
        val known = juzs(1..1, HifzStrength.LOST) + juzs(2..2, HifzStrength.WEAK)
        val record = begun(HifzPlan(HifzPath.RESTORE, minutes = 20), known)
        assertEquals(22, MushafUnits.all[record.items().first().unit].page)
        assertTrue(record.items().all { it.part == HifzPart.WEAK || it.part == HifzPart.ROUND })
        // What is forgotten is no part of the round until it is back.
        assertTrue(record.items().none { it.part == HifzPart.ROUND && MushafUnits.all[it.unit].page < 22 })
    }

    @Test
    fun daysOffAndPausesHaveNoPortionUnlessAsked() {
        val plan = HifzPlan(HifzPath.CONTINUE, weekdays = setOf(1, 2, 3))
        val record = begun(plan, juzs(1..1))
        assertEquals(HifzDayMode.REST, record.day?.mode)
        assertTrue(record.items().isEmpty())
        assertTrue(record.after(HifzCommand.Day(HifzDayMode.NORMAL), SUNDAY).items().isNotEmpty())
        assertTrue(record.on(SUNDAY + 1).items().isNotEmpty())
        val paused = record.after(HifzCommand.Plan(plan.copy(paused = true)), SUNDAY + 1)
        assertTrue(paused.on(SUNDAY + 2).items().isEmpty())
    }

    @Test
    fun aLightDayKeepsWhatIsDone() {
        val record = begun(HifzPlan(HifzPath.CONTINUE, minutes = 30), juzs(1..5))
        val done = record.recite(record.items().first(), SUNDAY)
        val light = done.after(HifzCommand.Day(HifzDayMode.LIGHT), SUNDAY)
        assertTrue(light.items().first().done)
        assertTrue(light.items().size < record.items().size)
    }

    @Test
    fun adviceComesWithALongRoundAndNeverStopsTheLesson() {
        val record = begun(HifzPlan(HifzPath.CONTINUE, minutes = 10, newLines = 15, start = 202), juzs(1..10))
        val view = hifzView(record, SUNDAY)
        assertEquals(HifzAdviceKind.ROUND, view.advice?.kind)
        assertTrue((view.advice?.minutes ?: 0) > 10)
        assertTrue(record.items().any { it.part == HifzPart.NEW })
        val later = record.after(HifzCommand.Plan(record.plan.copy(adviceFrom = SUNDAY + 14)), SUNDAY)
        assertNull(hifzView(later, SUNDAY).advice)
        val stopped = record.after(HifzCommand.Plan(record.plan.copy(newFrom = SUNDAY + 7)), SUNDAY)
        assertTrue(stopped.items().none { it.part == HifzPart.NEW })
        assertTrue(stopped.on(SUNDAY + 7).items().any { it.part == HifzPart.NEW })
    }

    @Test
    fun theNightsShareTheirPagesOut() {
        val goal = HifzGoal(HifzGoalKind.TARAWEEH, SUNDAY, nights = 29)
        val nights = (1..29).map { night -> goal.night(night).map { it.id } }
        assertEquals(MushafUnits.all.map { it.id }, nights.flatten())
        assertTrue(nights.all { it.isNotEmpty() })
        val record = begun(HifzPlan(HifzPath.MAINTAIN, minutes = 60, goal = goal), juzs(1..30))
        assertEquals(nights[0], record.items().filter { it.part == HifzPart.NIGHT }.map { it.unit })
        assertTrue(
            record
                .items()
                .filter { it.part == HifzPart.ROUND }
                .map { it.unit }
                .containsAll(nights[1]),
        )
    }

    @Test
    fun wholePagesAreCountedAsTheMushafCountsThem() {
        fun known(range: IntRange) = hifzView(begun(HifzPlan(HifzPath.MAINTAIN), juzs(range)), SUNDAY).totals.known
        assertEquals(604, known(1..30))
        assertEquals(20, known(2..2))
        // Surahs begin all over its pages.
        assertEquals(MushafUnits.pagesOfJuz(30).count(), known(30..30))
    }

    @Test
    fun aGoalTellsThePaceItNeeds() {
        val goal = HifzGoal(HifzGoalKind.EXAM, SUNDAY + 20, firstPage = 1, lastPage = 41)
        val record = begun(HifzPlan(HifzPath.CONTINUE, newLines = 7, start = 22, goal = goal), juzs(1..1))
        val view = assertNotNull(hifzView(record, SUNDAY).goal)
        assertEquals(20, view.pagesLeft)
        assertEquals(15, view.linesADay)
        assertEquals(false, view.onTime)
        assertNull(hifzView(record.on(SUNDAY + 21), SUNDAY + 21).goal)
    }

    @Test
    fun theRecordReadsBackAndDamageIsTold() {
        val record = begun(HifzPlan(HifzPath.CONTINUE, newLines = 7), juzs(1..3)).reciteAll(SUNDAY)
        assertEquals(record, decodeHifz(encodeHifz(record)))
        assertNull(decodeHifz("{\"units\":"))
        assertNull(decodeHifz("[]"))
        val foreign = """{"units":[{"id":9999,"from":1,"to":2},{"id":0,"from":1,"to":7}],"sweep":-4,"later":1}"""
        val read = assertNotNull(decodeHifz(foreign))
        assertEquals(listOf(0), read.units.map { it.id })
        assertEquals(0, read.sweep)
    }
}
