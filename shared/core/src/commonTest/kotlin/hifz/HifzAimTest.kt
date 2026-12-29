package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.sync.SYNC_VERSION
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val SUNDAY = 20_807
private val Mulk = HifzScope(surahs = listOf(67))
private val Amma = HifzScope(juzs = listOf(30))

private fun begun(
    plan: HifzPlan,
    known: List<HifzKnown> = emptyList(),
) = HifzRecord().after(HifzCommand.Begin(plan, known), SUNDAY)

/** Memorizes and reviews all that each day asks for, from [from] until [until]. */
private fun HifzRecord.reciting(
    from: Int,
    until: Int,
): HifzRecord =
    (from..until).fold(this) { record, day ->
        val asked = record.on(day)
        val items = asked.day!!.items.filter { !it.done }
        val recited =
            items.mapIndexed { index, item ->
                val at = day * 100_000L + index
                HifzRecitation(item.unit, at, HifzStrength.STRONG, from = item.from, to = item.to)
            }
        asked.after(HifzCommand.Recite(recited), day)
    }

private fun HifzRecord.target(today: Int = SUNDAY) = assertNotNull(hifzView(on(today), today).target)

class HifzAimTest {
    @Test
    fun aSurahIsMemorizedAloneAndOnTheDayThatWasTold() {
        // «الإخلاص» shares its page with two others, of which nothing may be asked.
        val plan = HifzPlan(newLines = 3, weekdays = setOf(0, 2, 4))
        for (scope in listOf(HifzScope(surahs = listOf(112)), Mulk, Amma)) {
            val record = begun(plan.aimedAt(HifzTarget(scope)))
            val end = assertNotNull(record.target().end)
            val before = record.reciting(SUNDAY, end - 1)
            assertTrue(before.target(end).pagesLeft > 0, "$scope")
            val after = before.reciting(end, end)
            assertEquals(0, after.target(end).pagesLeft, "$scope")
            assertEquals(scope.resolved().map { it.id }, after.units.map { it.id })
            assertTrue(
                after
                    .on(end + 1)
                    .day!!
                    .items
                    .none { it.part == HifzPart.NEW },
                "$scope",
            )
        }
    }

    @Test
    fun aTargetLeavesTheReviewOfTheRestAlone() {
        val known = MushafUnits.ofJuz(1).map { HifzKnown(it.id, HifzStrength.STRONG) }
        val plan = HifzPlan(HifzPath.CONTINUE)
        val with = begun(plan.aimedAt(HifzTarget(Mulk)), known)
        assertEquals(begun(plan, known).roundUnits(SUNDAY), with.roundUnits(SUNDAY))
    }

    @Test
    fun aLateTargetHasTwoWaysOutAndBothHold() {
        val by = SUNDAY + 13
        val record = begun(HifzPlan(newLines = 3).aimedAt(HifzTarget(Amma, by + 30)))
        val late = record.target()
        assertEquals(false, late.onTime)
        for (plan in listOf(assertNotNull(late.raise), assertNotNull(late.move))) {
            assertEquals(true, record.after(HifzCommand.Plan(plan), SUNDAY).target().onTime)
        }
        assertEquals(3, late.move!!.newLines)
        // A juz in two weeks is more than is offered, and a day that is over can only be moved.
        assertNull(record.copy(plan = record.plan.copy(target = HifzTarget(Amma, SUNDAY + 5))).target().raise)
        assertNull(record.target(by + 40).raise)
        assertNotNull(record.target(by + 40).move)
    }

    @Test
    fun aDayYearsAwayThatIsMissedCanStillBeMoved() {
        val whole = HifzScope(juzs = (1..30).toList())
        val plan = HifzPlan(weekdays = setOf(0)).aimedAt(HifzTarget(whole, SUNDAY + 12 * 365))
        val record = begun(assertNotNull(HifzRecord().inTime(plan, SUNDAY)))
        assertTrue(record.target().onTime)
        assertNotNull(record.target(SUNDAY + 400).move)
    }

    @Test
    fun withoutADayNothingIsLateAndWithoutLinesThereIsNoEnd() {
        val open = begun(HifzPlan(newLines = 3).aimedAt(HifzTarget(Amma)))
        assertEquals(true, open.target(SUNDAY + 900).onTime)
        val still = begun(HifzPlan().aimedAt(HifzTarget(Amma, SUNDAY + 90))).target()
        assertNull(still.end)
        assertNull(still.move)
        assertNotNull(still.raise)
    }

    @Test
    fun thePreviewIsWhatTheDaysThenAskFor() {
        val known = MushafUnits.ofJuz(1).map { HifzKnown(it.id, HifzStrength.FAIR) }
        val plan = HifzPlan(HifzPath.CONTINUE, weekdays = setOf(0, 1, 3)).aimedAt(HifzTarget(Mulk), lines = 8)
        val aim = HifzRecord().after(HifzCommand.Begin(HifzPlan(), known), SUNDAY).aim(plan, SUNDAY)
        assertEquals(listOf(SUNDAY, SUNDAY + 1, SUNDAY + 3), aim.days.map { it.day })
        var record = begun(plan, known)
        for (ahead in aim.days) {
            record = record.on(ahead.day)
            val new = record.day!!.items.filter { it.part == HifzPart.NEW }
            assertEquals(new.sumOf { it.lines }, ahead.lines)
            assertEquals(new.map { HifzUnit(it.unit, it.from, it.to) }.places(), ahead.new)
            record = record.reciting(ahead.day, ahead.day)
        }
    }

    @Test
    fun aDayChosenGetsTheFewestLinesThatReachIt() {
        val plan = HifzPlan().aimedAt(HifzTarget(Amma, SUNDAY + 60))
        val paced = assertNotNull(HifzRecord().inTime(plan, SUNDAY))
        assertTrue(assertNotNull(HifzRecord().aim(paced, SUNDAY).target).onTime)
        val less = HifzRecord().aim(paced.copy(newLines = paced.newLines - 1), SUNDAY).target!!
        assertEquals(false, less.onTime)
        assertNull(HifzRecord().inTime(plan.copy(target = HifzTarget(Amma, SUNDAY + 3)), SUNDAY))
        // Further away than the days are looked through without a day: what is offered is still in time.
        val saturdays = HifzPlan(weekdays = setOf(6))
        val far = saturdays.aimedAt(HifzTarget(HifzScope(juzs = (1..30).toList()), SUNDAY + 12 * 365))
        assertEquals(true, HifzRecord().aim(assertNotNull(HifzRecord().inTime(far, SUNDAY)), SUNDAY).target?.onTime)
    }

    @Test
    fun anOlderAppStillReadsTheRecord() {
        val record = begun(HifzPlan(newLines = 3).aimedAt(HifzTarget(Mulk, SUNDAY + 9)))
        assertEquals(record, decodeHifz(encodeHifz(record)))
        // It knows neither the field nor a name it could stumble over, and the sync asks it to update first.
        assertEquals(null, record.plan.goal)
        assertTrue(SYNC_VERSION >= 6)
        val lost = encodeHifz(record).replace("\"surahs\":[67]", "\"surahs\":[670]")
        assertNull(assertNotNull(decodeHifz(lost)).plan.target)
    }

    @Test
    fun readyTargetsLeaveOutWhatIsMemorizedAndKeepTheReadersAmount() {
        val known = MushafUnits.ofSurah(67).map { HifzKnown(it.id) }
        val offers = begun(HifzPlan(newLines = 15), known).hifzOffers(SUNDAY)
        assertTrue(offers.none { it.template == HifzTemplate.MULK })
        assertTrue(offers.all { it.plan.newLines == 15 && it.end != null && !it.set && !it.replaces })
    }
}
