package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzPart
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzReason
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the screens of «حفظي» work out themselves, between the reader and the record. */
class HifzFlowTest {
    private val begun =
        HifzRecord().after(
            HifzCommand.Begin(
                HifzPlan(),
                listOf(HifzKnown(10, HifzStrength.FAIR), HifzKnown(11, HifzStrength.STRONG)),
            ),
            TODAY,
        )

    @Test
    fun picksSurviveTheProcessAndLeaveWhatWasNotTouched() {
        val picks = KnownPicks.of(begun)
        assertEquals(picks, KnownPicks.decoded(picks.encoded()))
        val part = KnownPicks(picks.units + (12 to Pick(HifzStrength.WEAK, 2, 4)))
        assertEquals(part, KnownPicks.decoded(part.encoded()))
        assertTrue(picks.changes(begun).isEmpty())

        val recited = begun.after(HifzCommand.Recite(listOf(HifzRecitation(10, 1, HifzStrength.STRONG))), TODAY)
        val edited = KnownPicks.of(recited).toggled(listOf(11)).toggled(listOf(12))
        val after = edited.changes(recited).fold(recited) { record, command -> record.after(command, TODAY) }
        assertEquals(listOf(10, 12), after.units.map { it.id })
        assertEquals(
            1,
            after.units
                .first()
                .results.size,
        )
    }

    @Test
    fun theSessionGoesOnToWhatIsLeftAndComesBackForWhatWasPassedOver() {
        fun item(
            unit: Int,
            done: Boolean = false,
        ) = HifzItem(unit, 1, 5, HifzPart.ROUND, HifzReason.IDLE, done = done)
        assertEquals("1:1", listOf(item(1), item(2)).keyAfter(null))
        assertEquals("3:1", listOf(item(1), item(2, done = true), item(3)).keyAfter("2:1"))
        assertEquals("1:1", listOf(item(1), item(2, done = true)).keyAfter("2:1"))
        assertNull(listOf(item(1, done = true)).keyAfter("1:1"))
    }

    @Test
    fun aPlacementEndsWhenItsAnswersSettleItOrItsQuestionsRunOut() {
        val question = HifzQuestion(HifzQuestionKind.CONTINUE, 1, 2, 3)

        fun run(
            asked: Int,
            vararg grades: HifzStrength,
        ) = HifzTestRun(List(asked) { question }, grades.map { HifzAnswer(question, it) })
        val right = HifzStrength.STRONG
        val wrong = HifzStrength.LOST
        val kind = HifzTestKind.PLACEMENT
        assertEquals(false, run(10, right, right).finished(kind))
        assertEquals(HifzStrength.STRONG, run(10, right, right, right, right, right).placed())
        assertEquals(HifzStrength.LOST, run(10, wrong, wrong, wrong, wrong, wrong).placed())
        // A juz with two pages known ends without a verdict: so few answers do not tell.
        assertTrue(run(2, right, right).finished(kind))
        assertNull(run(2, right, right).placed())
    }

    @Test
    fun theReminderKnowsTheDaysOffAndThePortionDone() {
        val settings = ReminderSettings(portion = true)
        assertTrue(settings.knowing(HifzRecord()).portionDays.isEmpty(), "nothing to remind of")
        assertNull(settings.knowing(begun).portionDoneDay)
        val all =
            begun.sessionItems().map {
                HifzRecitation(
                    it.unit,
                    1,
                    HifzStrength.STRONG,
                    from = it.from,
                    to = it.to,
                )
            }
        val done = begun.after(HifzCommand.Recite(all), TODAY)
        assertEquals(TODAY, settings.knowing(done).portionDoneDay)
        val paused = done.copy(plan = done.plan.copy(paused = true))
        assertTrue(settings.knowing(paused).portionDays.isEmpty())
    }

    private companion object {
        const val TODAY = 20_454
    }
}
