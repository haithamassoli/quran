package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tour_listen_name
import com.haithamassoli.aywabayan.ui.resources.tour_marks_name
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_name
import com.haithamassoli.aywabayan.ui.resources.tour_read_name
import com.haithamassoli.aywabayan.ui.resources.tour_setup_name
import org.jetbrains.compose.resources.StringResource

/*
 * The tour is a fixed welcome and goal choice, four practice lessons and the display setup. The goals only decide
 * the order of the lessons: every lesson is still shown, so a reader who picks nothing, or the wrong thing, misses
 * nothing. The choice lives as long as the tour does and is never stored.
 */

/** What the reader wants from the mushaf, each answered by one lesson. */
internal enum class TourGoal {
    READING,
    MEMORIZING,
    LISTENING,
    STUDY,
}

/** One practice task of a lesson. Ticking it only fills its checklist row; it never blocks «التالي». */
internal enum class TourTask {
    SHOW_BARS,
    SEARCH,
    BOOKMARK,
    MODES,
    PEEK,
    REVEAL,
    MARK,
    PLAY,
    RECITER,
    MIC,
}

internal enum class TourStep(
    /** The name after the step number in the caption; the welcome and the goals have none. */
    val caption: StringResource? = null,
    /** The goal that brings this lesson forward; null for the fixed steps. */
    val goal: TourGoal? = null,
    val tasks: List<TourTask> = emptyList(),
) {
    WELCOME,
    GOALS,
    READ(Res.string.tour_read_name, TourGoal.READING, listOf(TourTask.SHOW_BARS, TourTask.SEARCH)),
    MARKS(Res.string.tour_marks_name, TourGoal.STUDY, listOf(TourTask.BOOKMARK, TourTask.MODES)),
    MEMORIZE(
        Res.string.tour_memorize_name,
        TourGoal.MEMORIZING,
        listOf(TourTask.PEEK, TourTask.REVEAL, TourTask.MARK),
    ),
    LISTEN(Res.string.tour_listen_name, TourGoal.LISTENING, listOf(TourTask.PLAY, TourTask.RECITER, TourTask.MIC)),
    SETUP(Res.string.tour_setup_name),
    ;

    companion object {
        val lessons: List<TourStep> = entries.filter { it.goal != null }
    }
}

/** Every step, with the lessons of the chosen [goals] first and the others after them, each group in tour order. */
internal fun tourSteps(goals: Set<TourGoal>): List<TourStep> =
    listOf(TourStep.WELCOME, TourStep.GOALS) +
        TourStep.lessons.sortedBy { it.goal !in goals } +
        TourStep.SETUP

/**
 * Where the reader is in the tour and what they tried. The ticks survive going back and forth, so a lesson the
 * reader returns to does not ask for the same tasks again.
 */
@Stable
internal class TourState(
    index: Int = 0,
    goals: Set<TourGoal> = emptySet(),
    done: Set<TourTask> = emptySet(),
) {
    var index by mutableIntStateOf(index)
        private set
    var goals by mutableStateOf(goals)
        private set
    var done by mutableStateOf(done)
        private set

    /** Whether the last move went forward, so the next step can come in from the side the reader is heading to. */
    var forward by mutableStateOf(true)
        private set

    // The order is read from the goals each time. They change only on the goals step, also when «السابق» comes back
    // to it after a lesson; that step stands before every lesson, so a new order never moves the reader's place.
    val steps: List<TourStep> get() = tourSteps(goals)
    val step: TourStep get() = steps[index]
    val isFirst: Boolean get() = index == 0
    val isLast: Boolean get() = index == steps.lastIndex

    fun toggle(goal: TourGoal) {
        goals = if (goal in goals) goals - goal else goals + goal
    }

    fun complete(task: TourTask) {
        if (task !in done) done = done + task
    }

    /** Moves to the next step; false on the last one, where the caller closes the tour instead. */
    fun next(): Boolean {
        if (isLast) return false
        forward = true
        index++
        return true
    }

    /** Moves to the previous step; false on the first one, where only a replay may leave. */
    fun back(): Boolean {
        if (isFirst) return false
        forward = false
        index--
        return true
    }

    companion object {
        val Saver: Saver<TourState, Any> =
            listSaver(
                save = { state ->
                    listOf(
                        state.index,
                        state.goals.map { it.ordinal },
                        state.done.map { it.ordinal },
                    )
                },
                restore = { saved ->
                    TourState(
                        index = saved[0] as Int,
                        goals = (saved[1] as List<*>).map { TourGoal.entries[it as Int] }.toSet(),
                        done = (saved[2] as List<*>).map { TourTask.entries[it as Int] }.toSet(),
                    )
                },
            )
    }
}
