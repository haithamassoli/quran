package com.haithamassoli.aywabayan.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderDay

/** «الصلاة القادمة»: one prayer and the time left to it, for the home screen and the lock screens that take widgets. */
internal class NextPrayerWidget : DailyWidget() {
    /** One cell high, it has no room for its label. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        receive { context.refreshWidgets() }
    }
}

/**
 * [exact] for the countdown, which runs on past the prayer, below zero, until the next one is drawn. It never wakes
 * the phone: a widget nobody looks at can wait.
 */
internal fun AlarmManager.refreshWidgetsAt(
    at: Long,
    operation: PendingIntent,
    exact: Boolean,
) {
    if (exact && exactAllowed()) {
        try {
            setExact(AlarmManager.RTC, at, operation)
            return
        } catch (_: SecurityException) {
            // As in scheduleNotification: the access can go between the check and the alarm.
        }
    }
    // `set` alone may come most of an hour late; ten minutes is the shortest window Android promises to keep.
    setWindow(AlarmManager.RTC, at, REFRESH_WINDOW_MILLIS, operation)
}

private const val REFRESH_WINDOW_MILLIS = 10 * 60 * 1000L

internal inline fun nextPrayer(
    now: Long,
    today: ReminderDay,
    tomorrow: () -> ReminderDay,
): PrayerTime = today.prayers.firstOrNull { it.atMillis > now } ?: tomorrow().prayers.first()

/** In dp: below it, the label, the prayer over its time and the countdown do not fit under each other. */
private const val LOW = 100

internal fun AppWidgetManager.isLow(id: Int): Boolean =
    getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, LOW) in 1 until LOW

/** [low] drops the label and puts the time beside the prayer. [running] is false where nothing would move it on. */
internal fun Context.countdown(
    today: ReminderDay,
    next: PrayerTime,
    low: Boolean = false,
    running: Boolean = true,
): RemoteViews =
    widget(R.layout.widget_countdown).apply {
        setViewVisibility(R.id.countdown_place, if (low) View.GONE else View.VISIBLE)
        setTextViewText(R.id.countdown_place, getString(R.string.widget_countdown_place, today.city))
        val prayer = if (low) R.string.widget_countdown_short else R.string.widget_entry
        setTextViewText(R.id.countdown_prayer, getString(prayer, next.name, next.time))
        setViewVisibility(R.id.countdown_timer, if (running) View.VISIBLE else View.GONE)
        if (running) {
            // The launcher counts, in its own language's digits: a Chronometer takes no others.
            setChronometerCountDown(R.id.countdown_timer, true)
            val base = SystemClock.elapsedRealtime() + next.atMillis - System.currentTimeMillis()
            setChronometer(R.id.countdown_timer, base, getString(R.string.widget_countdown_left), true)
        }
    }
