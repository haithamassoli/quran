package com.haithamassoli.aywabayan.reminders

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Size
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.content.edit
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.TasbihProgress
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.tomorrow
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.widgets.FOUR_CELLS
import com.haithamassoli.aywabayan.widgets.LOW
import com.haithamassoli.aywabayan.widgets.THREE_CELLS
import com.haithamassoli.aywabayan.widgets.TWO_CELLS
import com.haithamassoli.aywabayan.widgets.WidgetDrawing
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.lookKey
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.panel
import com.haithamassoli.aywabayan.widgets.ringText
import com.haithamassoli.aywabayan.widgets.show
import com.haithamassoli.aywabayan.widgets.update
import kotlin.math.min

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

    /** Each has a layout for the size it is given. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        receive { context.showTasbih() }
    }
}

private const val COUNT = "tasbih"
internal val Context.tasbihCount get() = reminderPreferences.getInt(COUNT, 0)

internal inline fun <reified T : AppWidgetProvider> Context.widgetIds(): IntArray =
    AppWidgetManager.getInstance(this).getAppWidgetIds(ComponentName(this, T::class.java))

internal fun Context.widget(
    layout: Int,
    widget: HomeWidget,
    ground: WidgetTone = WidgetTone.PANEL,
): RemoteViews = panel(layout, remindersLink(), widget, ground)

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
        manager.update(prayer, FOUR_CELLS) { timetable(today, next, it) }
        manager.update(countdown, TWO_CELLS) { countdown(today, next, it) }
        refreshAt = minOf(refreshAt, next.atMillis)
    }
    manager.update(dhikr, THREE_CELLS) { quote(HomeWidget.DHIKR, today.dhikr, it) }
    manager.update(dua, THREE_CELLS) { quote(HomeWidget.DUA, today.dua, it) }
    alarms.refreshWidgetsAt(refreshAt, update, exact = countdown.isNotEmpty())
}

/** [widget] is the dhikr or the dua. A low one keeps all its height for the text. */
private fun Context.quote(
    widget: HomeWidget,
    text: String,
    size: Size,
): RemoteViews {
    val dhikr = widget == HomeWidget.DHIKR
    val ground = if (dhikr) WidgetTone.SECONDARY else WidgetTone.TERTIARY
    val ink = if (dhikr) WidgetTone.ON_SECONDARY else WidgetTone.ON_TERTIARY
    return widget(if (dhikr) R.layout.widget_quote else R.layout.widget_dua, widget, ground).apply {
        show(R.id.quote_header, size.height >= LOW)
        pad(this@quote, size, QUOTE_PADDING, R.id.quote_panel, TINY_QUOTE_PADDING)
        setTextViewText(R.id.quote, text)
        paint(widget) {
            icon(R.id.widget_decor, WidgetTone.TEXT)
            badge(R.id.quote_icon, ground = ink, icon = ground)
            text(R.id.quote_title, ink)
            text(R.id.quote, ink)
        }
    }
}

/** In dp: around the quote, as the layouts have it, and one cell high on a phone held sideways. */
private const val QUOTE_PADDING = 14
private const val TINY_QUOTE_PADDING = 6

internal fun Context.incrementTasbih() {
    val count = tasbihCount + 1
    reminderPreferences.edit { putInt(COUNT, count) }
    Reminders.tasbih.update(count)
    showTasbih()
}

internal fun Context.showTasbih() {
    val ids = widgetIds<TasbihWidget>()
    if (ids.isEmpty()) return
    AppWidgetManager.getInstance(this).update(ids, TWO_CELLS) { tasbih(it) }
}

/** The beads and the button under each other, or beside each other in a widget wider than high. */
private fun Context.tasbih(
    size: Size,
    progress: TasbihProgress = Reminders.tasbih.progress,
): RemoteViews {
    val wide = size.width > size.height || size.height < LOW
    // What the layouts leave to the beads, in dp: a half beside the button, or all but the button under them.
    val side =
        if (wide) {
            min(size.height - PANEL, (size.width - PANEL) / 2)
        } else {
            min(size.width - PANEL, size.height - PANEL - TASBIH_BUTTON)
        }
    val western = WidgetLooks.western(HomeWidget.TASBIH)
    val layout = if (wide) R.layout.widget_tasbih_wide else R.layout.widget_tasbih
    return widget(layout, HomeWidget.TASBIH).apply {
        val count = progress.count.toString().displayDigits(western)
        setImageViewBitmap(R.id.tasbih_beads, WidgetDrawing.beads(progress.count))
        setTextViewText(R.id.tasbih_count, count)
        setTextViewTextSize(R.id.tasbih_count, TypedValue.COMPLEX_UNIT_DIP, ringText(side, count))
        setContentDescription(R.id.tasbih_count, getString(R.string.widget_count, count).displayDigits(western))
        val round = getString(R.string.widget_round, progress.round.toString())
        setTextViewText(R.id.tasbih_round, round.displayDigits(western))
        setTextViewTextSize(R.id.tasbih_round, TypedValue.COMPLEX_UNIT_DIP, side * ROUND_TEXT)
        show(R.id.tasbih_round, side >= ROUND_ROOM)
        // Half of a widget two cells wide has room for the + alone, and so has a very low one.
        val named = !wide || (size.width >= NAMED_BUTTON && size.height >= NAMED_BUTTON_HEIGHT)
        pad(this@tasbih, size)
        show(R.id.tasbih_label, named)
        setOnClickPendingIntent(R.id.tasbih_add, reminderIntent(INCREMENT))
        paint(HomeWidget.TASBIH) {
            icon(R.id.tasbih_track, WidgetTone.TRACK)
            icon(R.id.tasbih_beads, WidgetTone.ACCENT)
            text(R.id.tasbih_count, WidgetTone.TEXT)
            text(R.id.tasbih_round, WidgetTone.SECONDARY_TEXT)
            ground(R.id.tasbih_add, WidgetTone.ACCENT)
            icon(R.id.tasbih_add_icon, WidgetTone.ON_ACCENT)
            text(R.id.tasbih_label, WidgetTone.ON_ACCENT)
        }
    }
}

/** In dp: the padding of the panel, and the button of `widget_tasbih` with the gap over it. */
private const val PANEL = 16
private const val TASBIH_BUTTON = 60

/** The round under the count, in parts of the ring, and the least ring in dp that has room for it. */
private const val ROUND_TEXT = 0.1f
private const val ROUND_ROOM = 100

/** In dp: from both on, the half beside the beads holds «سبحان الله» under the +. */
private const val NAMED_BUTTON = 165
private const val NAMED_BUTTON_HEIGHT = 90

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
        HomeWidget.PRAYER -> timetable(moment.today, moment.next, FOUR_CELLS)

        HomeWidget.NEXT_PRAYER -> countdown(moment.today, moment.next, TWO_CELLS, running)

        HomeWidget.DHIKR -> quote(HomeWidget.DHIKR, moment.today.dhikr, THREE_CELLS)

        HomeWidget.DUA -> quote(HomeWidget.DUA, moment.today.dua, THREE_CELLS)

        HomeWidget.TASBIH -> tasbih(TWO_CELLS)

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
    if (widget == HomeWidget.TASBIH) {
        tasbih(TWO_CELLS, TasbihProgress(0))
    } else {
        pinPreview(widget, moment, running = false)
    }

/**
 * What [pickerPreview] shows at [moment], told without drawing it: the day, the city, its times and its look. The
 * picker keeps a preview for good, so a new key is what tells it is out of date.
 */
internal fun pickerPreviewKey(
    widget: HomeWidget,
    moment: WidgetMoment,
): String {
    val shown = if (widget == HomeWidget.TASBIH) "tasbih" else moment.today.hashCode().toString()
    return "$shown ${lookKey(widget)}"
}
