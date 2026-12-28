package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzPart
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.LessonTwin
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.lessonTwins
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.reader.Memorization
import com.haithamassoli.aywabayan.ui.reader.Passage
import com.haithamassoli.aywabayan.ui.reader.Recitation
import com.haithamassoli.aywabayan.ui.similar.rememberSimilarTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What to recite after [key]: the next item left, or an earlier one that was passed over; `null` when all is done. */
internal fun List<HifzItem>.keyAfter(key: String?): String? {
    val at = indexOfFirst { it.key == key }
    val left = withIndex().filter { !it.value.done }
    return (left.firstOrNull { it.index > at } ?: left.firstOrNull())?.value?.key
}

/**
 * Where the reader is in today's portion, over the mushaf. Saved with the reader: the portion itself is in the record,
 * so what is done of it needs no other memory, and a session ended by the system goes on from the same page.
 */
@Stable
internal class HifzSession(
    open: MutableState<Boolean>,
    cursor: MutableState<String?>,
    correcting: MutableState<Long?>,
    learned: MutableState<String?>,
    private val given: MutableState<String?>,
    private val before: MutableState<Boolean>,
) {
    var open by open
        private set

    /** [HifzItem.key] of the item on screen. */
    var cursor by cursor

    /** The time of the result being changed: sent again with it, the result takes the place of the first one. */
    var correcting by correcting

    /** The lesson whose text the reader has hidden to recite it. */
    var learned by learned

    /** The result given last, which the reader can still change: a grade is one tap, and a tap can slip. */
    val last: HifzGiven? get() = given.value?.let(HifzGiven::decoded)

    /** The height of the grades under the page, which the page keeps clear of. */
    var panelHeight by mutableStateOf(PanelEstimate)

    fun begin(
        item: String?,
        practicing: Boolean,
    ) {
        if (!open) before.value = practicing
        open = true
        cursor = item
        correcting = null
        learned = null
        given.value = null
    }

    /** Returns whether the reader was in memorization before the session, which then goes on. */
    fun end(): Boolean {
        open = false
        return before.value
    }

    fun gave(result: HifzGiven) {
        given.value = result.encoded()
    }

    fun correct(result: HifzGiven) {
        given.value = null
        cursor = result.item
        correcting = result.at
    }
}

/** Whether [item] is a lesson the reader has yet to hide and recite. */
private fun HifzSession.teaches(item: HifzItem?): Boolean =
    item?.part == HifzPart.NEW && learned != item.key && correcting == null

/** A result the reader gave to the item [item] ([HifzItem.key]) at the time [at]. */
internal data class HifzGiven(
    val item: String,
    val at: Long,
    val grade: HifzStrength,
) {
    fun encoded(): String = "$at $grade $item"

    companion object {
        fun decoded(text: String): HifzGiven =
            text.split(' ').let { (at, grade, item) -> HifzGiven(item, at.toLong(), HifzStrength.valueOf(grade)) }
    }
}

@Composable
internal fun rememberHifzSession(): HifzSession {
    val open = rememberSaveable { mutableStateOf(false) }
    val cursor = rememberSaveable { mutableStateOf<String?>(null) }
    val correcting = rememberSaveable { mutableStateOf<Long?>(null) }
    val learned = rememberSaveable { mutableStateOf<String?>(null) }
    val given = rememberSaveable { mutableStateOf<String?>(null) }
    val before = rememberSaveable { mutableStateOf(false) }
    return remember { HifzSession(open, cursor, correcting, learned, given, before) }
}

/** Today's portion for the session, read from the record only while a session is open. */
internal class HifzSessionViewModel(
    private val hifz: HifzRepository,
    private val logger: Logger,
) : ViewModel() {
    val record: StateFlow<HifzRecord?> =
        hifz.record
            .map { it.on(localDay()) }
            .flowOn(Dispatchers.Default)
            .catch { e -> logger.w(e) { "Could not read the portion of today" } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

    /** Returns the time that names the recitation, to correct it with. */
    fun recite(
        item: HifzItem,
        grade: HifzStrength,
        correcting: Long?,
        seconds: Int?,
    ): Long {
        val at = correcting ?: Clock.System.now().toEpochMilliseconds()
        val recitation = HifzRecitation(item.unit, at, grade, from = item.from, to = item.to)
        viewModelScope.launch {
            logger.attempt("save a recitation") { hifz.apply(HifzCommand.Recite(listOf(recitation), seconds)) }
        }
        return at
    }
}

/** What the controls of the session show: one item of the portion, or its end when [item] is `null`. */
internal class HifzStep(
    val session: HifzSession,
    val items: List<HifzItem>,
    val item: HifzItem?,
    val quiet: Boolean,
    val leave: () -> Unit,
    val grade: (HifzStrength) -> Unit,
    /** What of the lesson resembles something the reader memorized before. */
    val twins: List<LessonTwin> = emptyList(),
) {
    val done: Int get() = items.count { it.done }

    /** «أتممت ورد اليوم» is on screen. */
    val finished: Boolean get() = item == null && items.isNotEmpty() && items.all { it.done }

    /** Counts what is done and not the place in the list, which the reader need not follow: the ring says the same. */
    val number: Int get() = if (item?.done == true) done else done + 1

    /** A lesson shows its text until the reader hides it. */
    val learning: Boolean get() = session.teaches(item)

    /** «حفظته»: the lesson is hidden, to be recited. */
    fun learned() {
        session.learned = item?.key
    }

    val passage: Passage?
        get() = item?.let { Passage(MushafUnits.all[it.unit].surah, it.from, it.to) }
}

/**
 * Leads the reader through the portion: turns to the page of each item with its words hidden, and goes on once the
 * item is done, by the reader's grade or by a take that heard all of it. A take keeps its page until its review is
 * closed.
 */
@Composable
internal fun rememberHifzStep(
    session: HifzSession,
    practice: Memorization,
    navigate: (Int) -> Unit,
    leave: () -> Unit,
    viewModel: HifzSessionViewModel = koinViewModel(),
): HifzStep? {
    val record = viewModel.record.collectAsStateWithLifecycle().value ?: return null
    val items = remember(record) { record.sessionItems() }
    val item = items.firstOrNull { it.key == session.cursor }
    val idle = practice.recitation.phase == Recitation.Phase.IDLE
    LaunchedEffect(items, session.cursor, session.correcting, idle) {
        val passed = item == null || (item.done && session.correcting == null)
        if (passed && idle) session.cursor = items.keyAfter(session.cursor)
    }
    val turn by rememberUpdatedState(navigate)
    var begun by remember { mutableStateOf<TimeMark?>(null) }
    LaunchedEffect(item?.key) {
        val page = item?.let { MushafUnits.all[it.unit].page } ?: return@LaunchedEffect
        begun = TimeSource.Monotonic.markNow()
        if (page != practice.page) turn(page)
    }
    val step =
        HifzStep(
            session,
            items,
            item,
            record.plan.quiet,
            leave,
            grade = rememberGrade(session, item, viewModel) { begun },
            twins = rememberTwins(record, item.takeIf(session::teaches)),
        )
    val learning = step.learning
    // «استمع وردّد» may lead to another page and back: the exercise of this one is then as the reader left it.
    val start = remember(item?.key, learning) { ExerciseStart() }
    LaunchedEffect(item?.key, learning, practice) {
        val passage = step.passage ?: return@LaunchedEffect
        if (practice.page != item?.let { MushafUnits.all[it.unit].page }) return@LaunchedEffect
        start.arrange(practice, lesson = passage.takeIf { learning })
    }
    return step
}

/** Hides the page of an item once, and not again when the reader comes back to it. */
internal class ExerciseStart {
    private var arranged: Memorization? = null

    /** @param lesson what stays visible, to be learned first. */
    fun arrange(
        practice: Memorization,
        lesson: Passage?,
    ) {
        // A page that has to load again stands in with an exercise of no words, before its own comes back.
        if (practice === arranged || practice.words.isEmpty()) return
        arranged = practice
        practice.setPageVisible(false)
        if (lesson != null) practice.setPageVisible(true, practice.words.filter(lesson::contains))
    }
}

/** The [LessonTwin]s of [lesson], none without one. */
@Composable
private fun rememberTwins(
    record: HifzRecord,
    lesson: HifzItem?,
): List<LessonTwin> {
    val table = rememberSimilarTable(lesson != null)
    val twins by produceState(emptyList(), table, lesson?.key) {
        value =
            if (table == null || lesson == null) {
                emptyList()
            } else {
                withContext(Dispatchers.Default) { lessonTwins(record, table, listOf(lesson)) }
            }
    }
    return twins
}

@Composable
private fun rememberGrade(
    session: HifzSession,
    item: HifzItem?,
    viewModel: HifzSessionViewModel,
    begun: () -> TimeMark?,
): (HifzStrength) -> Unit {
    val haptics = LocalHapticFeedback.current
    return { grade ->
        if (item != null) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            // Learning a lesson takes as long as it takes: it says nothing of how fast a page is reviewed.
            val seconds =
                begun()?.elapsedNow()?.inWholeSeconds?.toInt()?.takeIf {
                    item.part != HifzPart.NEW && session.correcting == null && it in 1..LONGEST_PAGE
                }
            val at = viewModel.recite(item, grade, session.correcting, seconds)
            session.correcting = null
            session.gave(HifzGiven(item.key, at, grade))
            // The lesson stays with the reader, who reads it again.
            if (item.part == HifzPart.NEW && grade == HifzStrength.LOST) session.learned = null
        }
    }
}

/** A page left open during a phone call says nothing of the reader's pace. */
private const val LONGEST_PAGE = 600
private val PanelEstimate = 224.dp

/** What the session's controls need of the memorization around them. */
internal class SessionActions(
    val recite: () -> Unit,
    val listen: () -> Unit,
    /** Shows an ayah beside those like it. */
    val compare: (AyahKey) -> Unit,
)
