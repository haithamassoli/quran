package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class OwnTestsTest {
    private val questions = List(3) { HifzQuestion(HifzQuestionKind.CONTINUE, it, it, it) }

    private fun answer(at: Int) = HifzAnswer(questions[at], HifzStrength.STRONG)

    /** A clock that cut a question off would lose an answer the reader is in the middle of. */
    @Test
    fun aTestAgainstTheClockEndsWithTheAnswerInHandAndNotBefore() {
        val spec = TestDraft(length = TestLength.TIME, minutes = 5).spec
        val one = HifzTestRun(questions).answered(answer(0), spec, 299.seconds)
        assertFalse(one.finished(spec))
        val two = one.answered(answer(1), spec, 6.minutes)
        assertTrue(two.finished(spec))
        assertEquals(2, two.answers.size)
    }

    @Test
    fun aTestWithoutLimitAsksOnWhenItsQuestionsRunOut() {
        val spec = TestDraft(length = TestLength.ENDLESS).spec
        val all = HifzTestRun(questions.take(1)).answered(answer(0), spec, 90.minutes)
        assertNull(all.question)
        assertFalse(all.finished(spec))
        assertEquals(questions[1], all.goingOn(questions.drop(1)).question)
        assertTrue(all.goingOn(emptyList()).finished(spec))
        // Its missed questions are as many as they are, and end.
        val again = spec.retry(HifzTestRun(questions, listOf(HifzAnswer(questions[0], HifzStrength.LOST))))
        assertTrue(again != null && !again.open)
    }

    @Test
    fun nothingIsWrittenOfATrial() {
        val run = HifzTestRun(questions.take(1), listOf(answer(0)))
        assertTrue(run.commands(TestDraft(dry = true).spec, HifzRecord(), at = 1, today = 1).isEmpty())
        assertEquals(1, run.commands(TestDraft().spec, HifzRecord(), at = 1, today = 1).size)
    }

    /** What the builder shows of a kept test is what it asks: saved again untouched it stays the same. */
    @Test
    fun aKeptTestOpensInTheBuilderAsItWasMade() {
        val drafts =
            listOf(
                TestDraft(length = TestLength.TIME, minutes = 30, mix = TestMix.MIXED),
                TestDraft(scope = HifzScope(juzs = listOf(29), surahs = listOf(36)), count = 20, lines = 15),
                TestDraft(mix = TestMix.OWN, own = listOf(HifzQuestionKind.ORDER), length = TestLength.ENDLESS),
                TestDraft(exam = true, lines = 15),
            )
        for (draft in drafts) {
            val kept = draft.saved(id = 1, name = "الفجر", at = 2)
            assertEquals(kept, TestDraft.of(kept).saved(id = 1, name = "الفجر", at = 2))
        }
    }

    @Test
    fun otherQuestionsAreNotOfferedWhereThereAreNone() {
        assertTrue(quickTest.anew() != quickTest)
        assertNull(pairsTest(listOf("2:1|2:2")).anew())
        assertNull(TestDraft(scope = HifzScope(ayahs = listOf(4))).spec.anew())
    }
}
