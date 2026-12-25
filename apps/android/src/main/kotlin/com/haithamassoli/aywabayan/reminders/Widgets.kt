package com.haithamassoli.aywabayan.reminders

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderDay
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.TasbihProgress
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import com.haithamassoli.aywabayan.ui.reminders.tomorrow
import com.haithamassoli.aywabayan.ui.settings.HomeWidget

internal class PrayerWidget : DailyWidget()

internal class DhikrWidget : DailyWidget()

internal class DuaWidget : DailyWidget()

/** A non-wakeup alarm advances the timetable at the next prayer and rotates both quotes at city midnight. */
internal abstract class DailyWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        receive { context.refreshWidgets() }
    }

    override fun onDisabled(context: Context) {
        receive { context.refreshWidgets() }
    }
}

internal class TasbihWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        receive { context.showTasbih() }
    }
}

private const val COUNT = "tasbih"
internal val Context.tasbihCount get() = reminderPreferences.getInt(COUNT, 0)
private val cells = listOf(R.id.fajr, R.id.dhuhr, R.id.asr, R.id.maghrib, R.id.isha)

internal inline fun <reified T : AppWidgetProvider> Context.widgetIds(): IntArray =
    AppWidgetManager.getInstance(this).getAppWidgetIds(ComponentName(this, T::class.java))

internal fun Context.widget(layout: Int) =
    RemoteViews(packageName, layout).apply {
        setOnClickPendingIntent(R.id.widget_panel, remindersLink())
    }

internal fun Context.refreshWidgets() {
    val alarms = getSystemService(AlarmManager::class.java)
    val update = reminderIntent(UPDATE_WIDGETS)
    val prayer = widgetIds<PrayerWidget>()
    val countdown = widgetIds<NextPrayerWidget>()
    val dhikr = widgetIds<DhikrWidget>()
    val dua = widgetIds<DuaWidget>()
    if (listOf(prayer, countdown, dhikr, dua).all { it.isEmpty() }) {
        alarms.cancel(update)
        return
    }
    val now = System.currentTimeMillis()
    val (today, tomorrow) = Reminders.days(now, 2)
    val manager = AppWidgetManager.getInstance(this)
    var refreshAt = tomorrow.startMillis
    if (prayer.isNotEmpty() || countdown.isNotEmpty()) {
        val next = nextPrayer(now, today) { tomorrow }
        if (prayer.isNotEmpty()) manager.updateAppWidget(prayer, timetable(today, next))
        for (id in countdown) manager.updateAppWidget(id, countdown(today, next, manager.isLow(id)))
        refreshAt = minOf(refreshAt, next.atMillis)
    }
    if (dhikr.isNotEmpty()) manager.updateAppWidget(dhikr, quote(today.dhikr))
    if (dua.isNotEmpty()) manager.updateAppWidget(dua, quote(today.dua))
    alarms.refreshWidgetsAt(refreshAt, update, exact = countdown.isNotEmpty())
}

private fun Context.timetable(
    today: ReminderDay,
    next: PrayerTime,
): RemoteViews =
    widget(R.layout.widget_prayer).apply {
        // TextClock runs in the launcher while visible. No per-second work in the app.
        setString(R.id.city_clock, "setTimeZone", today.zone)
        setViewVisibility(R.id.city_clock, if (today.liveWidget) View.VISIBLE else View.GONE)
        setTextViewText(R.id.prayer_next, getString(R.string.widget_next_prayer, today.city, next.name, next.time))
        today.prayers.forEachIndexed { index, prayer ->
            val id = cells[index]
            setTextViewText(id, getString(R.string.widget_entry, prayer.name, prayer.time))
            // A launcher can reuse the previous view. Clear the former highlight explicitly.
            setInt(id, "setBackgroundResource", if (prayer == next) R.drawable.widget_button else 0)
            setTextColor(id, getColor(if (prayer == next) R.color.widget_accent else R.color.widget_foreground))
        }
    }

private fun Context.quote(text: String): RemoteViews =
    widget(R.layout.widget_quote).apply { setTextViewText(R.id.quote, text) }

internal fun Context.incrementTasbih() {
    val count = tasbihCount + 1
    reminderPreferences.edit { putInt(COUNT, count) }
    Reminders.tasbih.update(count)
    showTasbih()
}

internal fun Context.showTasbih() {
    val ids = widgetIds<TasbihWidget>()
    if (ids.isEmpty()) return
    AppWidgetManager.getInstance(this).updateAppWidget(ids, tasbih())
}

private fun Context.tasbih(progress: TasbihProgress = Reminders.tasbih.progress): RemoteViews =
    widget(R.layout.widget_tasbih).apply {
        setTextViewText(
            R.id.tasbih_count,
            getString(R.string.widget_count, progress.count.displayNumber()).displayDigits(),
        )
        setTextViewText(R.id.tasbih_round, getString(R.string.widget_round, progress.round.displayNumber()))
        setOnClickPendingIntent(R.id.tasbih_add, reminderIntent(INCREMENT))
    }

/**
 * What the reminder widgets show at the moment [now]. One of these for several widgets keeps them, and the key kept
 * for each, on the same day when midnight passes in between, and plans that day only once; the day after it, only
 * when its first prayer is the next.
 */
internal class WidgetMoment(
    now: Long = System.currentTimeMillis(),
) {
    val today by lazy { Reminders.days(now, 1).first() }
    val next by lazy { nextPrayer(now, today) { Reminders.tomorrow(now) } }
}

/**
 * What a reminder widget would show if placed now, for the launcher's «add to home screen» dialog: today's times,
 * dhikr and dua and the reader's count, where the layout's own preview has placeholders. `null` for the others: the
 * reading widgets have theirs (`AndroidReadingWidgets.pinPreview`), and the player keeps its layout preview.
 */
internal fun Context.pinPreview(
    widget: HomeWidget,
    moment: WidgetMoment = WidgetMoment(),
    running: Boolean = true,
): RemoteViews? =
    when (widget) {
        HomeWidget.PRAYER -> timetable(moment.today, moment.next)

        HomeWidget.NEXT_PRAYER -> countdown(moment.today, moment.next, running = running)

        HomeWidget.DHIKR -> quote(moment.today.dhikr)

        HomeWidget.DUA -> quote(moment.today.dua)

        HomeWidget.TASBIH -> tasbih()

        HomeWidget.BOOKMARKS, HomeWidget.WIRD, HomeWidget.DAILY_WIRD, HomeWidget.AYAH,
        HomeWidget.LISTENING_COVER, HomeWidget.LISTENING_BAR, HomeWidget.LISTENING_STAGE,
        -> null
    }

/**
 * The launcher picker's preview of a reminder widget. The tasbih shows a new round there, not the reader's count of
 * the moment, and the next prayer has no countdown, which would run on below zero.
 */
internal fun Context.pickerPreview(
    widget: HomeWidget,
    moment: WidgetMoment,
): RemoteViews? =
    if (widget == HomeWidget.TASBIH) tasbih(TasbihProgress(0)) else pinPreview(widget, moment, running = false)

/**
 * What [pickerPreview] shows at [moment], told without drawing it: the day, the city, its times and the digits. The
 * picker keeps a preview for good, so a new key is what tells it is out of date.
 */
internal fun pickerPreviewKey(
    widget: HomeWidget,
    moment: WidgetMoment,
): String {
    val digits = ReminderDigits.western
    return if (widget == HomeWidget.TASBIH) "tasbih $digits" else "${moment.today.hashCode()} $digits"
}
