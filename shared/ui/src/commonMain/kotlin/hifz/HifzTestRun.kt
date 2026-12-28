package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.hifzDeck
import com.haithamassoli.aywabayan.core.hifz.placement
import com.haithamassoli.aywabayan.core.hifz.placementRounds
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** A test under way: its questions stay the same when the app is closed and opened again in the middle. */
@Serializable
internal data class HifzTestRun(
    val questions: List<HifzQuestion>,
    val answers: List<HifzAnswer> = emptyList(),
    /** The reader ended it, or its time was over at the last answer: what is left of the questions is not asked. */
    val ended: Boolean = false,
    /** How many of the last [questions] were put off until the others are through, those come to since included. */
    val postponed: Int = 0,
    /** The one before this question was put off a moment ago, and can be taken back. */
    val justPostponed: Boolean = false,
) {
    val question: HifzQuestion? get() = questions.getOrNull(answers.size)

    /** The questions put off that have no answer yet. */
    val waiting: Int get() = minOf(postponed, questions.size - answers.size)

    /** The question now is one that was put off before. A second time would be a way around it. */
    val returned: Boolean get() = question != null && waiting == questions.size - answers.size
    val postponable: Boolean get() = !returned && questions.size - answers.size > 1

    /** The question now is asked after all the others. */
    fun postpone(): HifzTestRun {
        if (!postponable) return this
        val now = questions[answers.size]
        val others = questions.filterIndexed { index, _ -> index != answers.size }
        return copy(questions = others + now, postponed = waiting + 1, justPostponed = true)
    }

    /** The one put off last is asked now. */
    fun undone(): HifzTestRun {
        if (!justPostponed) return this
        val before = questions.take(answers.size)
        val left = questions.drop(answers.size)
        return copy(
            questions = before + left.last() + left.dropLast(1),
            postponed = waiting - 1,
            justPostponed = false,
        )
    }

    /** How firm the juz of a placement is, once its answers say so; a few pages of it may have too few questions. */
    fun placed(): HifzStrength? {
        val right = answers.count { it.grade >= HifzStrength.FAIR }
        return placement(right, answers.size)
    }

    fun finished(spec: HifzTestSpec): Boolean {
        val settled = spec.kind == HifzTestKind.PLACEMENT && placed() != null
        // The questions of an open test run out only until there are more ([HifzTestRun.goingOn]).
        val through = question == null && !spec.open
        return answers.isNotEmpty() && (ended || settled || through)
    }

    /**
     * With [answer], [spent] into the test. The clock ends a test here and nowhere else: a question on the screen when
     * the time is over is still answered.
     */
    fun answered(
        answer: HifzAnswer,
        spec: HifzTestSpec,
        spent: Duration,
    ): HifzTestRun =
        copy(
            answers = answers + answer,
            ended = ended || spec.left(spent) == Duration.ZERO,
            justPostponed = false,
        )

    /** With the questions of the next deck; none at all end it. */
    fun goingOn(more: List<HifzQuestion>): HifzTestRun =
        copy(questions = questions + more, ended = more.isEmpty(), postponed = 0)
}

/** It ends by the clock or by the reader. The questions missed in one, asked again, are counted. */
internal val HifzTestSpec.open: Boolean get() = request.open && again.isEmpty()

/** What is left of its time after [spent]; `null` for a test without a clock. */
internal fun HifzTestSpec.left(spent: Duration): Duration? =
    request.minutes
        .takeIf { it > 0 && open }
        ?.let { (it.minutes - spent).coerceAtLeast(Duration.ZERO) }

/** The ayahs a test asks about and how far it has come, kept as text so that it survives the process. */
@Stable
internal class TestProgress(
    private val spec: HifzTestSpec,
    private val saved: MutableState<String?>,
    private val spentMillis: MutableState<Long>,
) {
    var rows by mutableStateOf<List<SearchableAyah>?>(null)

    /** `null` when it cannot be read: the pairs then come from the wording alone. */
    var similar by mutableStateOf<SimilarTable?>(null)
    var failed by mutableStateOf(false)
    val run by derivedStateOf { saved.value?.let { Json.decodeFromString<HifzTestRun>(it) } }
    val finished by derivedStateOf { run?.finished(spec) == true }

    /** What is left of the time, in whole seconds, so that what shows it is drawn anew no more often. */
    val left: Duration? by derivedStateOf {
        spec.left(spentMillis.value.milliseconds)?.let { (it + ALMOST_A_SECOND).inWholeSeconds.seconds }
    }

    fun keep(run: HifzTestRun) {
        saved.value = Json.encodeToString(run)
    }

    /** Takes [answer] for question number [at] of the test: two buttons pressed at once are one answer. */
    fun answer(
        at: Int,
        answer: HifzAnswer,
    ) {
        val now = run?.takeIf { it.answers.size == at && !finished } ?: return
        keep(now.answered(answer, spec, spentMillis.value.milliseconds))
    }

    /** An exam gives its questions in their order, and a placement needs each answer to choose the next. */
    val postponable: Boolean
        get() =
            run?.postponable == true && spec.marking == null && spec.examiner == null &&
                spec.kind != HifzTestKind.PLACEMENT && left != Duration.ZERO

    /** Puts off the question of [shown]: the swipe and the button at once put off one. */
    fun postpone(shown: HifzTestRun) {
        if (run == shown && postponable) keep(shown.postpone())
    }

    fun undoPostpone(shown: HifzTestRun) {
        if (run == shown) keep(shown.undone())
    }

    /** «إنهاء», after at least one answer. */
    fun end() {
        run?.takeIf { it.answers.isNotEmpty() }?.let { keep(it.copy(ended = true)) }
    }

    fun spend(time: Duration) {
        spentMillis.value += time.inWholeMilliseconds
    }

    /** The questions still to ask, or `null` while there are some. */
    fun deck(record: HifzRecord): List<HifzQuestion>? {
        val texts = rows?.map { it.text }
        if (texts == null || finished || run?.question != null) return null
        val deck =
            hifzDeck(
                record,
                spec.request,
                texts,
                similar = similar,
                before = run?.answers.orEmpty().map { it.question },
            )
        return if (spec.kind == HifzTestKind.PLACEMENT) placementRounds(deck) else deck
    }
}

@Composable
internal fun rememberTestProgress(
    spec: HifzTestSpec,
    record: HifzRecord?,
): TestProgress {
    val search = koinInject<SearchRepository>()
    val logger = koinInject<Logger>()
    val tables = koinInject<SimilarTables>()
    val saved = rememberSaveable { mutableStateOf<String?>(null) }
    val spent = rememberSaveable { mutableLongStateOf(0) }
    val progress = remember { TestProgress(spec, saved, spent) }
    LaunchedEffect(progress) {
        // Before the ayahs, which begin the test. No other question needs it, and it is long.
        if (HifzQuestionKind.SIMILAR in spec.request.kinds) progress.similar = tables.load()
        progress.rows = logger.loadOrNull("the ayahs to ask about") { search.searchableAyahs() }
        progress.failed = progress.rows == null
    }
    val used = progress.run?.let { it.question == null && !progress.finished && it.questions.isNotEmpty() } ?: true
    LaunchedEffect(progress.rows, record == null, used) {
        if (!used || progress.rows == null || record == null) return@LaunchedEffect
        val run = progress.run
        if (run == null && spec.again.isNotEmpty()) return@LaunchedEffect progress.keep(HifzTestRun(spec.again))
        val more = withContext(Dispatchers.Default) { progress.deck(record) } ?: return@LaunchedEffect
        progress.keep(run?.goingOn(more) ?: HifzTestRun(more))
    }
    TestClock(progress)
    return progress
}

/** The time of a test passes only while its questions are in front of the reader. */
@Composable
private fun TestClock(progress: TestProgress) {
    // A test that comes back with its question has the ayahs to show it by a moment later.
    val running =
        progress.rows != null && progress.run?.question != null && !progress.finished &&
            progress.left?.let { it > Duration.ZERO } == true
    if (!running) return
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(progress, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var mark = TimeSource.Monotonic.markNow()
            while (true) {
                delay(TICK)
                progress.spend(mark.elapsedNow())
                mark = TimeSource.Monotonic.markNow()
            }
        }
    }
}

private val TICK = 250.milliseconds
private val ALMOST_A_SECOND = 999.milliseconds
