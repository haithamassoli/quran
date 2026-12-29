package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.core.reminders.isIn
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.decodeWirdCommand
import com.haithamassoli.aywabayan.core.wird.encodeWirdCommand
import com.haithamassoli.aywabayan.core.wird.khatmaPage
import com.haithamassoli.aywabayan.core.wird.toComplete
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.undone
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.hifz.localDay
import com.haithamassoli.aywabayan.ui.hifz.localDays
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps what lives outside the app's screens, the notification and the widget, in step with the record of the wird, and
 * takes the answers they give.
 *
 * The platforms call [answer], [add] and [settle] with no screen open, and maybe in a process started for that alone.
 * Each returns only when the record is stored and the widget and the reminder have been told: the system may end the
 * process right after. They throw what the store throws, which Swift has to be told of.
 */
class WirdCenter internal constructor(
    private val wird: WirdRepository,
    private val host: WirdWidgetHost?,
    private val logger: Logger,
    private val words: WirdWords = WirdWords(),
    private val today: () -> Int = ::localDay,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    planning: CoroutineContext = Dispatchers.Default,
) {
    private val opened = MutableStateFlow(0)
    private val delivery = WirdDelivery(wird, host, words, today, planning)

    /** The app came to the front: from now on every change of the record is passed on. */
    @OptIn(FlowPreview::class)
    internal fun refresh() {
        opened.value++
        scope.launch { logger.attempt("take in the taps of the wird's widget") { settle() } }
        if (opened.value > 1) return
        scope.launch {
            // The reminder keeps what the coming days ask for only while it is on.
            val reminds = Reminders.settings.map { it.wird }.distinctUntilChanged()
            // A day that turns while the app is open is told too, or the widget would show the new one the old reading.
            combine(wird.record, localDays(), opened, reminds) { _, _, _, _ -> }
                // A reading is written down every half a minute, and the widget need not redraw for each.
                .debounce(SETTLING)
                .catch { e -> logger.w(e) { "Could not read the wird for its widget and its reminder" } }
                .collect { logger.attempt("tell the widget and the reminder of the wird") { delivery.publish() } }
        }
    }

    /** Takes in what the widget counted by itself. Before the reminders are planned, or a wird done there rings. */
    @Throws(Exception::class)
    suspend fun settle() {
        val taps = host?.tapped().orEmpty()
        val day = today()
        if (taps.isEmpty()) return
        val before = wird.record.first()
        val after =
            wird.update { record ->
                taps.fold(record) { all, tap ->
                    all.after(WirdCommand.Widget(tap.day, WirdTaps(tap.pages, tap.minutes, tap.tafsir)), day)
                }
            }
        if (after != before) delivery.publish()
    }

    /** One tap on the + of a widget that can reach the record: [step] more of [tap] ([WirdCardDay]). */
    @Throws(Exception::class)
    suspend fun add(
        tap: String,
        step: Int,
    ) {
        settle()
        // A card of a surah has no +, but one drawn before can still be tapped.
        if (tap == SURAH) return
        val day = today()
        send(
            when (tap) {
                PAGES -> WirdCommand.Add(day, pages = step)
                MINUTES -> WirdCommand.Add(day, minutes = step)
                else -> WirdCommand.Add(day, tafsir = step)
            },
        )
    }

    /**
     * An answer to the notification about [part] of [day], with the [undo] of the reply it was given to. An empty part
     * is all of the day. `null` when there is nothing more to say and the notification can go.
     */
    @Throws(Exception::class)
    suspend fun answer(
        id: String,
        day: Int,
        undo: String?,
        part: String,
    ): WirdReply? {
        // The widget may have read some of it already.
        settle()
        return when (WirdAnswer.of(id)) {
            WirdAnswer.READ -> {
                val record = wird.record.first()
                val local = today()
                // On a day lived twice on a trip, what the reminder said is of the record's own day.
                val rest = record.toComplete(if (day == local) record.today(local) else day) { it.isIn(part) }
                rest?.let { send(it) }
                words.readReply(day, rest?.let { encodeWirdCommand(it.undone()) }.orEmpty())
            }

            WirdAnswer.PAUSE -> {
                paused(day, SHORT_PAUSE)
            }

            WirdAnswer.WEEK -> {
                paused(day, WEEK_PAUSE)
            }

            WirdAnswer.UNDO -> {
                undo?.let(::decodeWirdCommand)?.let { send(it) }
                null
            }

            null -> {
                null
            }
        }
    }

    /** The label of an answer's button. */
    @Throws(Exception::class)
    suspend fun label(answer: WirdAnswer): String = words.label(answer)

    /** Where the khatma under way goes on from now, with what the widget counted since; `null` when there is none. */
    internal suspend fun khatmaPage(): Int? {
        logger.attempt("take in the taps of the wird's widget") { settle() }
        val record = wird.record.first()
        return record.khatmaPage(record.today(today()))
    }

    private suspend fun paused(
        day: Int,
        days: Int,
    ): WirdReply {
        send(WirdCommand.Pause(days))
        return words.pauseReply(day, today(), days, encodeWirdCommand(WirdCommand.Resume))
    }

    private suspend fun send(command: WirdCommand) {
        val day = today()
        wird.update { it.after(command, day) }
        delivery.publish()
    }

    private companion object {
        const val SHORT_PAUSE = 3
        const val WEEK_PAUSE = 7
        val SETTLING = 1.seconds
    }
}

/** Keeps the widget and the reminder of the wird in step with the app. */
@Composable
internal fun WirdCenterEffect() {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { KoinPlatform.getKoin().get<WirdCenter>().refresh() }
}

/** For Swift, which has no Koin: the center of this process. */
object WirdAccess {
    fun center(): WirdCenter = KoinPlatform.getKoin().get()
}
