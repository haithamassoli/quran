package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.mutableStateOf
import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzExaminer
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzMarking
import com.haithamassoli.aywabayan.core.hifz.HifzPart
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzReason
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.knowing
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.Memorization
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.TestClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** What the screens of «حفظي» work out themselves, between the reader and the record. */
@OptIn(ExperimentalCoroutinesApi::class)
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

    /** «استمع وردّد» may lead away for so long that the page of the lesson has to load again. */
    @Test
    fun aLessonWhosePageLoadsAgainKeepsTheWordsRevealed() {
        fun exercise(words: List<WordRef>) = Memorization(299, words, MemorizationPreferences(), save = {})
        val words = (1..3).map { WordRef(AyahKey(18, 54), it) }
        val exercise = exercise(words)
        val start = ExerciseStart()
        start.arrange(exercise, lesson = null)
        exercise.reveal(words.first())
        start.arrange(exercise(emptyList()), lesson = null)
        start.arrange(exercise, lesson = null)
        assertTrue(exercise.visible(words.first()))
        assertFalse(exercise.visible(words.last()))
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
        val juz = placementOf(2)
        assertEquals(false, run(10, right, right).finished(juz))
        assertEquals(HifzStrength.STRONG, run(10, right, right, right, right, right).placed())
        assertEquals(HifzStrength.LOST, run(10, wrong, wrong, wrong, wrong, wrong).placed())
        // A juz with two pages known ends without a verdict: so few answers do not tell.
        assertTrue(run(2, right, right).finished(juz))
        assertNull(run(2, right, right).placed())
    }

    /** A question put off comes once more, after the others, and cannot be put off again. */
    @Test
    fun aQuestionPutOffIsAskedAtTheEnd() {
        val questions = List(3) { HifzQuestion(HifzQuestionKind.COMPLETE, it, it, it) }

        fun HifzTestRun.answered() = answered(HifzAnswer(question!!, HifzStrength.STRONG), quickTest, Duration.ZERO)
        val start = HifzTestRun(questions).answered()
        val off = start.postpone()
        assertEquals(listOf(0, 2, 1), off.questions.map { it.ayah })
        assertEquals(false, off.returned)
        assertEquals(questions, off.undone().questions)
        assertEquals(0, off.undone().waiting)
        // The last of the others can be put off too; it comes back after the first.
        val both = off.postpone()
        assertEquals(1, both.question?.ayah)
        assertTrue(both.returned && !both.postponable)
        assertEquals(both, both.postpone())
        assertEquals(2, both.undone().question?.ayah)
        val back = off.answered()
        assertTrue(back.returned && !back.justPostponed)
        assertEquals(back, back.undone())
        assertEquals(1, back.waiting)
        assertEquals(0, back.answered().waiting)
        // The questions an endless test goes on with are new ones.
        assertTrue(back.answered().goingOn(questions).postponable)
    }

    @Test
    fun anExamAPlacementAndATimeThatIsOverKeepTheirQuestions() {
        val run = HifzTestRun(List(3) { HifzQuestion(HifzQuestionKind.COMPLETE, it, it, it) })

        fun off(
            spec: HifzTestSpec,
            spent: Duration = Duration.ZERO,
        ) = TestProgress(spec, mutableStateOf(null), mutableStateOf(spent.inWholeMilliseconds)).run {
            keep(run)
            postpone(run)
            this.run != run
        }
        val timed = quickTest.copy(request = quickTest.request.copy(minutes = 5))
        assertTrue(off(quickTest) && off(timed))
        assertEquals(false, off(timed, spent = 5.minutes))
        assertEquals(false, off(quickTest.copy(marking = HifzMarking(), examiner = HifzExaminer.APP)))
        assertEquals(false, off(quickTest.copy(kind = HifzTestKind.PLACEMENT)))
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

    @Test
    fun aReminderLearnsOfTheDaysOffAsItIsTurnedOn() =
        runTest(UnconfinedTestDispatcher()) {
            Reminders.save(ReminderSettings())
            val hifz = FakeHifzRepository(begun.copy(plan = begun.plan.copy(weekdays = setOf(0, 2, 4))))
            backgroundScope.launch { tellPortionReminder(hifz, Logger(StaticConfig())) }
            assertEquals(0, hifz.record.subscriptionCount.value, "Read for a reminder that is off")

            Reminders.save(ReminderSettings(portion = true))
            assertEquals(setOf(0, 2, 4), Reminders.settings.value.portionDays)
            Reminders.save(ReminderSettings())
        }

    @Test
    fun whatATestMissesIsAskedAboutAmongTheWeakSpotsAgain() =
        runTest {
            val settings = FakeSettingsRepository()
            settings.updateMemorization { it.copy(review = it.review.copy(mastered = setOf("2:1", "2:2"))) }
            val changes = HifzChanges(FakeHifzRepository(), settings, this, Logger(StaticConfig()), TestClock())
            for (missed in listOf(emptyList(), listOf("2:1"), listOf("2:1", "3:5"))) {
                val test =
                    HifzTest(1, TODAY, HifzTestKind.QUICK, 2, 50, asked = 5, right = 3, score = 60, missed = missed)
                changes.finish(listOf(HifzCommand.Test(test)))
            }
            testScheduler.advanceUntilIdle()
            val review = settings.memorization.value.review
            assertEquals(setOf("2:1", "3:5"), review.confirmed)
            assertEquals(setOf("2:2"), review.mastered)
        }

    private companion object {
        const val TODAY = 20_454
    }
}
