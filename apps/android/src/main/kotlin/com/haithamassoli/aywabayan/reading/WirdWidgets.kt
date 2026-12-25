package com.haithamassoli.aywabayan.reading

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.reminders.receive
import com.haithamassoli.aywabayan.reminders.reminderJob
import com.haithamassoli.aywabayan.reminders.widgetIds
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCenter
import com.haithamassoli.aywabayan.ui.wird.WirdTapped
import com.haithamassoli.aywabayan.ui.wird.WirdWidgetHost
import com.haithamassoli.aywabayan.widgets.FOUR_CELLS
import com.haithamassoli.aywabayan.widgets.update
import kotlinx.coroutines.Job
import org.koin.core.context.GlobalContext

/** «وردي»: what is read of today's wird and the + that adds to it, with the days of the week when it is wide. */
internal class DailyWirdWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) = redraw()

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) = redraw()

    /** Nothing is left to draw; the midnight alarm may have to go. */
    override fun onDisabled(context: Context) = redraw()

    private fun redraw() = receive { GlobalContext.get().get<AndroidWirdWidgets>().draw() }
}

/**
 * The widget «وردي» of [WirdWidgetHost]. As the reading widgets, every delivery goes to [WirdWidgetStore] first and is
 * drawn from there in the reminders' queue, so that midnight and a process started by a broadcast draw the same.
 *
 * Its + writes to the record itself (ReminderReceiver, `addToWird`), so there are never taps to hand back.
 */
internal class AndroidWirdWidgets(
    private val context: Context,
) : WirdWidgetHost {
    private val store = WirdWidgetStore(context)
    private val views = WirdWidgetViews(context)
    private val manager get() = AppWidgetManager.getInstance(context)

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

    /** Draws once for all the placed widgets of one size, and nothing when none is placed. */
    fun draw() {
        context.followMidnight()
        val days = store.days
        val today = today()
        manager.update(context.widgetIds<DailyWirdWidget>(), FOUR_CELLS) { views.wird(days, today, it) }
    }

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

/** How a day of the week is marked under the ring. */
internal enum class DayMark { DONE, PART, EMPTY, REST }

internal val WirdCardDay.mark: DayMark
    get() =
        when (state) {
            "done" -> DayMark.DONE

            "rest", "paused", "none" -> DayMark.REST

            // Counted and never judged: any reading does the day.
            "open" -> if (value > 0) DayMark.DONE else DayMark.EMPTY

            // Due, part or missed. A day that has passed since the delivery still says «due».
            else -> if (value > 0 && target > 0) DayMark.PART else DayMark.EMPTY
        }

private const val DAYS_IN_WEEK = 7

/** The + of the widget, a broadcast to ReminderReceiver ([addToWird]). */
internal const val WIRD_ADD = "com.haithamassoli.aywabayan.WIRD_ADD"
internal const val EXTRA_TAP = "tap"
internal const val EXTRA_STEP = "step"

/** One tap on the +, written to the record and drawn before the broadcast ends, with the app maybe not running. */
internal suspend fun addToWird(intent: Intent) {
    val koin = GlobalContext.get()
    val tap = intent.getStringExtra(EXTRA_TAP) ?: return
    koin.get<WirdCenter>().add(tap, intent.getIntExtra(EXTRA_STEP, 1))
    koin.get<AndroidWirdWidgets>().drawn()
}
