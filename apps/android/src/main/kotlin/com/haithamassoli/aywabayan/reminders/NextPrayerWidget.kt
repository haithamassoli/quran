package com.haithamassoli.aywabayan.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.SystemClock
import android.util.Size
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.reminders.PrayerTime
import com.haithamassoli.aywabayan.core.reminders.ReminderDay
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.widgets.NARROW
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.fontScale
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.show

/** «الصلاة القادمة»: one prayer and the time left to it, for the home screen and the lock screens that take widgets. */
internal class NextPrayerWidget : DailyWidget()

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

/**
 * [size] is in dp. One cell high, the time stands beside the prayer and the place is dropped. [running] is false where
 * nothing would move the countdown on. [widget] is the one that wears it: a small «مواقيت الصلاة» is a next prayer too.
 */
internal fun Context.countdown(
    today: ReminderDay,
    next: PrayerTime,
    size: Size,
    running: Boolean = true,
    widget: HomeWidget = HomeWidget.NEXT_PRAYER,
): RemoteViews {
    val low = size.height < COUNTDOWN_LOW
    val layout = if (low) R.layout.widget_countdown_low else R.layout.widget_countdown
    val time = next.time.displayDigits(WidgetLooks.western(widget))
    return widget(layout, widget, WidgetTone.PRIMARY).apply {
        if (low) pad(this@countdown, size)
        setImageViewResource(R.id.countdown_icon, today.icon(next))
        if (low) {
            setTextViewText(R.id.countdown_prayer, getString(R.string.widget_countdown_short, next.name, time))
        } else {
            setTextViewText(
                R.id.countdown_place,
                when {
                    size.width >= NARROW -> getString(R.string.widget_countdown_place, today.city)

                    // Two lines of large text would leave the prayer itself none.
                    fontScale >= LARGE_TEXT -> today.city

                    else -> getString(R.string.widget_countdown_place_lines, today.city)
                },
            )
            setTextViewText(R.id.countdown_prayer, next.name)
            setTextViewText(R.id.countdown_time, time)
        }
        show(R.id.countdown_timer, running)
        if (running) {
            // The launcher counts, in its own language's digits: a Chronometer takes no others.
            setChronometerCountDown(R.id.countdown_timer, true)
            val base = SystemClock.elapsedRealtime() + next.atMillis - System.currentTimeMillis()
            setChronometer(R.id.countdown_timer, base, getString(R.string.widget_countdown_left), true)
        }
        paint(widget) {
            badge(R.id.countdown_icon)
            text(R.id.countdown_prayer, WidgetTone.ON_PRIMARY)
            if (!low) {
                text(R.id.countdown_place, WidgetTone.ON_PRIMARY)
                text(R.id.countdown_time, WidgetTone.ON_PRIMARY)
            }
            ground(R.id.countdown_timer, WidgetTone.ACCENT)
            text(R.id.countdown_timer, WidgetTone.ON_ACCENT)
        }
    }
}

/** In dp: below it, the prayer, its time and the countdown do not fit under each other. */
private const val COUNTDOWN_LOW = 175
private const val LARGE_TEXT = 1.3f
