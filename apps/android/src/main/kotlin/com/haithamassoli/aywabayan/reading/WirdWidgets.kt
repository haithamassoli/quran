package com.haithamassoli.aywabayan.reading

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import com.haithamassoli.aywabayan.core.wird.encodeWirdCommand
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.reminders.ReminderReceiver
import com.haithamassoli.aywabayan.reminders.reminderJob
import com.haithamassoli.aywabayan.reminders.widgetIds
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import com.haithamassoli.aywabayan.ui.wird.WirdCenter
import com.haithamassoli.aywabayan.ui.wird.WirdTapped
import com.haithamassoli.aywabayan.ui.wird.WirdWidgetHost
import com.haithamassoli.aywabayan.widgets.FOUR_CELLS
import com.haithamassoli.aywabayan.widgets.QueuedWidget
import com.haithamassoli.aywabayan.widgets.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import org.koin.core.context.GlobalContext

/** «وردي»: the wirds of today, each with the buttons that add to it, or one of them alone. */
internal class DailyWirdWidget : QueuedWidget({ GlobalContext.get().get<AndroidWirdWidgets>().draw() }) {
    override fun onDeleted(
        context: Context,
        appWidgetIds: IntArray,
    ) = GlobalContext.get().get<AndroidWirdWidgets>().forget(appWidgetIds)

    /** Before the launcher asks for the drawing of the new ids. */
    override fun onRestored(
        context: Context,
        oldWidgetIds: IntArray,
        newWidgetIds: IntArray,
    ) = GlobalContext.get().get<AndroidWirdWidgets>().restored(oldWidgetIds, newWidgetIds)
}

/**
 * The widget «وردي» of [WirdWidgetHost]. As the reading widgets, every delivery goes to [WirdWidgetStore] first and is
 * drawn from there in the reminders' queue, so that midnight and a process started by a broadcast draw the same.
 *
 * Its buttons write to the record themselves (ReminderReceiver, `addToWird`), so there are never taps to hand back.
 */
internal class AndroidWirdWidgets(
    private val context: Context,
) : WirdWidgetHost {
    private val store = WirdWidgetStore(context)
    private val views = WirdWidgetViews(context)
    private val manager get() = AppWidgetManager.getInstance(context)

    /** Where the rows stood before the last press. */
    @Volatile
    private var held: HeldRows? = null

    /** The last drawing asked for, which a broadcast waits for before it lets the process go. */
    @Volatile
    private var last: Job? = null

    override fun showDays(days: List<WirdCardDay>) {
        last =
            reminderJob {
                store.save(days)
                draw()
            }
    }

    override fun tapped(): List<WirdTapped> = emptyList()

    /**
     * Returns once what was delivered so far is drawn. Called in the queue itself, which goes on with the drawing while
     * this waits.
     */
    suspend fun drawn() {
        last?.join()
    }

    /**
     * Before a press is written: its rows stay where they are for a moment. A wird that is done goes under those still
     * to read, and at once a second quick press would hit the one that took its place.
     */
    fun hold() {
        val day = today()
        val now = SystemClock.elapsedRealtime()
        val rows =
            store.days
                ?.find { it.day == day }
                ?.held(held, now)
                ?.rows
                .orEmpty()
        held = HeldRows(day, rows.map { it.id }, until = now + HOLD)
        // Without the process the rows only move later, with the next drawing.
        reminderJob {
            delay(HOLD)
            if (held?.until?.let { it <= SystemClock.elapsedRealtime() } == true) draw()
        }
    }

    /** Draws once for all the placed widgets of one size that show the same, and nothing when none is placed. */
    fun draw() {
        context.followMidnight()
        val now = SystemClock.elapsedRealtime()
        val days = store.days?.map { it.held(held, now) }
        val today = today()
        val copies = context.widgetIds<DailyWirdWidget>()
        for ((pin, same) in copies.groupBy {
            days
                ?.weekOf(today)
                ?.today
                ?.pinned(store.pin(it))
                ?.id
        }) {
            manager.update(same.toIntArray(), FOUR_CELLS) { views.wird(days, today, it, pin) }
        }
    }

    /** What the reader can choose for the copy [widget]. */
    fun choices(widget: Int): WirdChoices = store.days.orEmpty().choices(today(), store.pin(widget))

    /** The copy [widget] shows the wird [id] alone from now on, or those of the day for `null`. */
    fun choose(
        widget: Int,
        id: String?,
    ) {
        store.pin(widget, id)
        reminderJob { draw() }
    }

    fun forget(widgets: IntArray) = widgets.forEach { store.pin(it, null) }

    fun restored(
        old: IntArray,
        new: IntArray,
    ) = store.movePins(old, new)

    /** What it would show if placed now, for the launcher's dialog. */
    fun pinPreview(): RemoteViews = views.wird(store.days, today(), FOUR_CELLS)
}

/** Today's day of the wird, and the seven of its week from Saturday: `null` for one the app did not deliver. */
internal data class WirdWeek(
    val today: WirdCardDay,
    val days: List<WirdCardDay?>,
)

/**
 * The week of [today], days since 1970-01-01 by the phone's own date, out of what was delivered. `null` when today is
 * not among them: the app has not been opened for weeks, or the clock went back.
 */
internal fun List<WirdCardDay>.weekOf(today: Int): WirdWeek? {
    val byDay = associateBy { it.day }
    val day = byDay[today] ?: return null
    val start = weekStart(today)
    return WirdWeek(day, (start until start + DAYS_IN_WEEK).map { byDay[it] })
}

/** The order of the rows of [day], kept [until] a moment of the clock that runs since the phone started. */
internal class HeldRows(
    val day: Int,
    val ids: List<String>,
    val until: Long,
)

/** The day with its rows as [order] has them, while that holds; one it does not know comes after them. */
internal fun WirdCardDay.held(
    order: HeldRows?,
    now: Long,
): WirdCardDay {
    if (order == null || order.day != day || now >= order.until) return this
    return copy(rows = rows.sortedBy { row -> order.ids.indexOf(row.id).takeIf { it >= 0 } ?: order.ids.size })
}

/** What the day asks for or counts, what is still to read first. Those that wait for another day are not among them. */
internal fun WirdCardDay.asked(): List<WirdCardRow> = rows.filter { it.state != REST }

/** The wird [id] on this day, also when it waits; `null` without one or when the reader has given it up. */
internal fun WirdCardDay.pinned(id: String?): WirdCardRow? = rows.firstOrNull { it.id == id }

/** The wirds a copy can show alone, by id, and the one it does. */
internal class WirdChoices(
    val wirds: List<Pair<String, String>>,
    val chosen: String?,
)

/**
 * Every wird of the days from [today] on: during a pause the day itself names only those it would have asked for. A
 * wird given up is no longer [chosen][pin], as the widget no longer shows it.
 */
internal fun List<WirdCardDay>.choices(
    today: Int,
    pin: String?,
): WirdChoices {
    val wirds =
        filter { it.day >= today }
            .flatMap { it.rows }
            .filter { it.id.isNotEmpty() }
            .distinctBy { it.id }
            .map { it.id to it.name }
    return WirdChoices(wirds, pin.takeIf { id -> wirds.any { it.first == id } })
}

/** How a day of the week is marked. */
internal enum class DayMark { DONE, PART, EMPTY, REST }

internal val WirdCardDay.mark: DayMark
    get() =
        when (state) {
            DONE -> {
                DayMark.DONE
            }

            REST, PAUSED, "none" -> {
                DayMark.REST
            }

            // Counted and never judged: any reading does the day, and an earlier one without any is not one missed.
            "open" -> {
                when {
                    share > 0 -> DayMark.DONE
                    rows.isEmpty() -> DayMark.REST
                    else -> DayMark.EMPTY
                }
            }

            // Due, part or missed. A day that has passed since the delivery still says «due».
            else -> {
                if (share > 0) DayMark.PART else DayMark.EMPTY
            }
        }

private const val DAYS_IN_WEEK = 7

/** In milliseconds: how long the rows stay where they are after a press, as in the widget of iOS. */
private const val HOLD = 10_000L

/** States of [WirdCardDay] and [WirdCardRow]. */
internal const val DONE = "done"
internal const val REST = "rest"
internal const val PAUSED = "paused"

/** The pages of [WirdCardRow.tap], of which the khatma and the reading each count one. */
internal const val PAGES = "pages"

internal val WirdCardRow.surah: Boolean get() = tap.startsWith("surah")

/** Whether a − has something to take back. A surah has its check for that. */
internal val WirdCardRow.canGoBack: Boolean get() = !surah && byHand > 0 && step > 0

/** What the check of a surah does: `null` for one read in the app, which stays read. */
internal fun WirdCardRow.press(): WirdPress? =
    when {
        state != DONE -> WirdPress(id, tap, 1)
        byHand > 0 -> WirdPress(id, tap, -1)
        else -> null
    }

/** A button of the wird [wird]: [by] more of [tap], less than 0 to take it back (`WirdCenter.tap`). */
internal data class WirdPress(
    val wird: String,
    val tap: String,
    val by: Int,
) {
    /** Tells one button's intent from another's, as Android compares pending intents without their extras. */
    val key: String get() = "wird-tap:$wird:$tap:$by"

    fun intent(context: Context): Intent =
        Intent(context, ReminderReceiver::class.java)
            .setAction(WIRD_ADD)
            .setData(Uri.fromParts("aywabayan", key, null))
            .putExtra(EXTRA_ROW, wird)
            .putExtra(EXTRA_TAP, tap)
            .putExtra(EXTRA_STEP, by)
            // The day it is drawn for: a press can come after midnight, before the widget is drawn again.
            .putExtra(EXTRA_DAY, today())
}

/** A button of the widget, a broadcast to ReminderReceiver ([addToWird]). A widget drawn before an update sends it too. */
internal const val WIRD_ADD = "com.haithamassoli.aywabayan.WIRD_ADD"
private const val EXTRA_ROW = "row"
private const val EXTRA_TAP = "tap"
private const val EXTRA_STEP = "step"
private const val EXTRA_DAY = "day"

/** One press, written to the record and drawn before the broadcast ends, with the app maybe not running. */
internal suspend fun addToWird(intent: Intent) {
    val koin = GlobalContext.get()
    val tap = intent.getStringExtra(EXTRA_TAP) ?: return
    koin.get<AndroidWirdWidgets>().hold()
    koin.get<WirdCenter>().tap(
        tap,
        by = intent.getIntExtra(EXTRA_STEP, 1),
        shown = intent.getIntExtra(EXTRA_DAY, today()),
        row = intent.getStringExtra(EXTRA_ROW).orEmpty(),
    )
    koin.get<AndroidWirdWidgets>().drawn()
}

/**
 * Has the shared code tell the widget its days again, with no screen open: after an update they are those that an
 * older version worked out, maybe with less than this one shows.
 */
internal suspend fun deliverWird(context: Context) {
    if (context.widgetIds<DailyWirdWidget>().isEmpty()) return
    val koin = GlobalContext.get()
    val today = today()
    // Counts nothing, and so changes nothing in the record; the answer to a notification delivers in any case.
    val nothing = encodeWirdCommand(WirdCommand.Widget(today, WirdTaps()))
    koin.get<WirdCenter>().answer(WirdAnswer.UNDO.id, today, nothing, part = "")
    koin.get<AndroidWirdWidgets>().drawn()
}
