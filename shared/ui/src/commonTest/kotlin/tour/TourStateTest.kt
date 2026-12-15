package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.runtime.saveable.SaverScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TourStateTest {
    @Test
    fun withoutGoalsTheLessonsKeepTheirOrder() {
        assertEquals(
            listOf(
                TourStep.WELCOME,
                TourStep.GOALS,
                TourStep.READ,
                TourStep.MARKS,
                TourStep.MEMORIZE,
                TourStep.LISTEN,
                TourStep.SETUP,
            ),
            tourSteps(emptySet()),
        )
    }

    @Test
    fun chosenGoalsComeFirstAndEveryLessonStays() {
        val steps = tourSteps(setOf(TourGoal.LISTENING, TourGoal.MEMORIZING))

        assertEquals(
            listOf(
                TourStep.WELCOME,
                TourStep.GOALS,
                TourStep.MEMORIZE,
                TourStep.LISTEN,
                TourStep.READ,
                TourStep.MARKS,
                TourStep.SETUP,
            ),
            steps,
        )
    }

    @Test
    fun studyBringsTheBookmarksAndModesLessonForward() {
        assertEquals(TourStep.MARKS, tourSteps(setOf(TourGoal.STUDY))[2])
    }

    @Test
    fun everyChoiceGivesSevenSteps() {
        val all = TourGoal.entries.toSet()
        assertEquals(7, tourSteps(all).size)
        assertEquals(tourSteps(emptySet()), tourSteps(all))
    }

    @Test
    fun nextStopsOnTheLastStepSoTheCallerCanClose() {
        val state = TourState()
        repeat(6) { assertTrue(state.next()) }

        assertTrue(state.isLast)
        assertEquals(TourStep.SETUP, state.step)
        assertFalse(state.next())
        assertEquals(6, state.index)
    }

    @Test
    fun backStopsOnTheWelcome() {
        val state = TourState()
        assertFalse(state.back())

        state.next()
        assertTrue(state.back())
        assertFalse(state.forward)
        assertTrue(state.isFirst)
    }

    @Test
    fun goalsReorderTheLessonsAfterTheGoalStep() {
        val state = TourState()
        state.next()
        state.toggle(TourGoal.LISTENING)
        state.next()

        assertEquals(TourStep.LISTEN, state.step)

        state.toggle(TourGoal.LISTENING)
        assertEquals(emptySet(), state.goals)
    }

    @Test
    fun ticksSurviveGoingBackAndForth() {
        val state = TourState(index = 2)
        state.complete(TourTask.SHOW_BARS)
        state.complete(TourTask.SHOW_BARS)
        state.back()
        state.next()

        assertEquals(setOf(TourTask.SHOW_BARS), state.done)
    }

    @Test
    fun everyLessonHasTasksAndTheFixedStepsHaveNone() {
        TourStep.lessons.forEach { assertTrue(it.tasks.isNotEmpty(), "$it") }
        listOf(TourStep.WELCOME, TourStep.GOALS, TourStep.SETUP).forEach { assertTrue(it.tasks.isEmpty(), "$it") }
        assertEquals(TourTask.entries.toSet(), TourStep.lessons.flatMap { it.tasks }.toSet())
    }

    @Test
    fun aRestoredTourKeepsItsPlaceGoalsAndTicks() {
        val state = TourState(index = 3, goals = setOf(TourGoal.STUDY), done = setOf(TourTask.MODES))
        val saved = with(TourState.Saver) { SaverScope { true }.save(state) }
        val restored = TourState.Saver.restore(checkNotNull(saved))

        assertEquals(3, restored?.index)
        assertEquals(setOf(TourGoal.STUDY), restored?.goals)
        assertEquals(setOf(TourTask.MODES), restored?.done)
    }

    @Test
    fun ayahEndsUseArabicIndicDigits() {
        assertEquals("﴿٤﴾", ayahEnd(4))
    }
}
