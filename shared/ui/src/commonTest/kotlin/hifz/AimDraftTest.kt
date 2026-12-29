package com.haithamassoli.aywabayan.ui.hifz

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzGoal
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.HifzTarget
import com.haithamassoli.aywabayan.core.hifz.HifzTemplate
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.hifzOffers
import com.haithamassoli.aywabayan.core.hifz.hifzView
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.hifz.planning
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.TestClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** «هدفي»: from what is chosen on it to the plan that is saved, and what becomes of one that is late. */
class AimDraftTest {
    private val amma = HifzScope(juzs = listOf(MushafUnits.JUZS))
    private val exam = HifzGoal(HifzGoalKind.EXAM, TODAY + 40, firstPage = 582)

    private fun begun(
        plan: HifzPlan,
        known: List<HifzKnown> = emptyList(),
    ) = HifzRecord().after(HifzCommand.Begin(plan, known), TODAY)

    private fun HifzRecord.now(day: Int = TODAY) = on(day).let { HifzNow(it, hifzView(it, day), day) }

    private fun AimDraft.on(record: HifzRecord) = comesTo(record, TODAY)

    @Test
    fun anAmountHasNoDayAndADayGetsItsAmount() {
        val record = HifzRecord()
        val draft = aimDraftOf(record.now()).copy(lines = 3)
        val plan = assertNotNull(draft.on(record).plan)
        assertEquals(HifzTarget(amma), plan.target)
        assertEquals(3, plan.newLines)
        // Whoever has no plan begins one with it.
        assertIs<HifzCommand.Begin>(record.planning(plan))

        val dated = draft.copy(by = TODAY + 60).on(record)
        assertEquals(TODAY + 60, dated.plan?.target?.by)
        assertTrue(dated.ready && assertNotNull(dated.target).onTime)
    }

    @Test
    fun aDayThatIsTooNearLeavesNothingToSaveButTheNearestThatIsNot() {
        val record = HifzRecord()
        val near = aimDraftOf(record.now()).copy(by = TODAY + 2)
        val outcome = near.on(record)
        assertFalse(outcome.ready)
        assertNull(outcome.plan)
        assertTrue(near.copy(by = outcome.nearest).on(record).ready)
    }

    @Test
    fun whatIsMemorizedInFullIsNotSetOutForAgain() {
        val record = begun(HifzPlan(), MushafUnits.ofJuz(MushafUnits.JUZS).map { HifzKnown(it.id) })
        for (by in listOf(null, TODAY + 30, TODAY - 1)) {
            val outcome = aimDraftOf(record.now()).copy(by = by).on(record)
            assertTrue(outcome.known && !outcome.ready, "$by")
        }
    }

    @Test
    fun aGoalAndATargetTakeEachOthersPlace() {
        val prepared = begun(HifzPlan(newLines = 3, goal = exam))
        val opened = aimDraftOf(prepared.now())
        assertEquals(AimTab.EXAM, opened.tab)
        assertEquals(prepared.plan, opened.on(prepared).plan)
        val aimed = assertNotNull(opened.copy(tab = AimTab.HIFZ).on(prepared).plan)
        assertNull(aimed.goal)
        assertEquals(amma, aimed.target?.scope)

        val back = aimDraftOf(begun(aimed).now()).copy(tab = AimTab.TARAWEEH).on(begun(aimed))
        assertNull(back.plan?.target)
        assertEquals(HifzGoalKind.TARAWEEH, back.plan?.goal?.kind)
        assertTrue(back.ready)
    }

    @Test
    fun aReadyTargetCustomizedAndLeftAsItIsIsTheOneThatIsBegunAtOnce() {
        val record = begun(HifzPlan(newLines = 5, weekdays = setOf(0, 2, 4), goal = exam))
        for (template in HifzTemplate.entries) {
            val offer = record.hifzOffers(TODAY).first { it.template == template }
            assertEquals(offer.plan, aimDraftOf(record.now(), template).on(record).plan)
        }
    }

    @Test
    fun aLateTargetOffersItsWaysAndEitherAdoptedBringsItInTime() =
        runTest {
            val by = TODAY + 40
            val record = begun(HifzPlan(newLines = 3, target = HifzTarget(amma, by)))
            val late = assertNotNull(record.now().view.late)
            for (way in listOf(assertNotNull(late.raise), assertNotNull(late.move))) {
                val hifz = FakeHifzRepository(record)
                val changes = HifzChanges(hifz, FakeSettingsRepository(), this, Logger(StaticConfig()), TestClock())
                changes.send(HifzCommand.Plan(way))
                testScheduler.advanceUntilIdle()
                assertEquals(way, hifz.record.value.plan)
                val now = hifz.record.value.now()
                assertTrue(assertNotNull(now.view.target).onTime)
                assertNull(now.view.late)
            }
            // A day that is over can only be moved, and a plan that stands still is not late.
            val over = assertNotNull(record.now(by + 5).view.late)
            assertNull(over.raise)
            assertNotNull(over.move)
            assertNull(begun(record.plan.copy(paused = true)).now().view.late)
        }

    @Test
    fun anExamThatIsLateIsNotMoved() {
        val late = assertNotNull(begun(HifzPlan(newLines = 3, goal = exam)).now().view.late)
        assertNotNull(late.raise)
        assertNull(late.move)
    }

    private companion object {
        const val TODAY = 20_807
    }
}
