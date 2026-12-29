package com.haithamassoli.aywabayan.reminders

import android.content.Context
import android.util.Size
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.reminders.PrayerTime
import com.haithamassoli.aywabayan.core.reminders.ReminderDay
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.widgets.LOW
import com.haithamassoli.aywabayan.widgets.NARROW
import com.haithamassoli.aywabayan.widgets.TALL
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.show

/**
 * «مواقيت الصلاة» in [size] dp: the next prayer large over the five of the day, side by side, or as a list from three
 * cells high. One cell high, the five alone; two cells wide, the list alone; and with neither, the next prayer. The
 * city and its clock have their place in the large one only.
 */
internal fun Context.timetable(
    today: ReminderDay,
    next: PrayerTime,
    size: Size,
): RemoteViews {
    val narrow = size.width < NARROW
    val low = size.height < LOW
    // Without its countdown: the exact alarm that one needs is kept for the reader who placed «الصلاة القادمة».
    if (narrow && low) return countdown(today, next, size, running = false, widget = HomeWidget.PRAYER)
    val list = narrow || size.height >= TALL
    val western = WidgetLooks.western(HomeWidget.PRAYER)
    return widget(if (list) R.layout.widget_prayer_tall else R.layout.widget_prayer, HomeWidget.PRAYER).apply {
        show(R.id.prayer_hero, !narrow && !low)
        setImageViewResource(R.id.prayer_icon, today.icon(next))
        setTextViewText(R.id.prayer_place, getString(R.string.widget_countdown_place, today.city))
        setTextViewText(R.id.prayer_name, next.name)
        setTextViewText(R.id.prayer_time, next.time.displayDigits(western))
        val large = if (size.width < ROOMY) HERO_TEXT else ROOMY_HERO_TEXT
        setTextViewTextSize(R.id.prayer_name, TypedValue.COMPLEX_UNIT_SP, large)
        setTextViewTextSize(R.id.prayer_time, TypedValue.COMPLEX_UNIT_SP, large)
        // TextClock runs in the launcher while visible. No per-second work in the app.
        setString(R.id.city_clock, "setTimeZone", today.zone)
        show(R.id.city_clock, today.liveWidget)
        // A launcher can reuse the previous views, with the prayers added to them.
        removeAllViews(R.id.prayer_times)
        // After the last of today it is the first of tomorrow, in the place of today's.
        val upcoming = today.prayers.indexOf(next).coerceAtLeast(0)
        today.prayers.forEachIndexed { index, prayer ->
            val tile = if (list) ROWS[index] else COLUMNS[index]
            addView(R.id.prayer_times, if (index == upcoming) nextCell(next, list) else cell(prayer, list, tile))
        }
        pad(this@timetable, size)
        paint(HomeWidget.PRAYER) {
            ground(R.id.prayer_hero, WidgetTone.PRIMARY)
            badge(R.id.prayer_icon)
            for (id in HERO_TEXTS) text(id, WidgetTone.ON_PRIMARY)
        }
    }
}

private fun Context.cell(
    prayer: PrayerTime,
    list: Boolean,
    @DrawableRes tile: Int,
): RemoteViews =
    RemoteViews(packageName, if (list) R.layout.widget_prayer_row else R.layout.widget_prayer_cell).apply {
        setTextViewText(R.id.prayer_cell_name, prayer.name)
        time(prayer)
        setInt(R.id.prayer_cell, "setBackgroundResource", tile)
        paintCell(WidgetTone.TILE, WidgetTone.TEXT)
    }

/** Another layout, not only colours set in code: before Android 12 those would not follow the launcher's night mode. */
private fun Context.nextCell(
    prayer: PrayerTime,
    list: Boolean,
): RemoteViews =
    RemoteViews(packageName, if (list) R.layout.widget_prayer_row_next else R.layout.widget_prayer_cell_next).apply {
        setTextViewText(R.id.prayer_cell_name, prayer.name)
        time(prayer)
        // The colour alone tells it from the others where the hero is hidden.
        setContentDescription(R.id.prayer_cell_name, getString(R.string.widget_next_prayer_spoken, prayer.name))
        paintCell(WidgetTone.ACCENT, WidgetTone.ON_ACCENT)
    }

private fun RemoteViews.time(prayer: PrayerTime) =
    setTextViewText(R.id.prayer_cell_time, prayer.time.displayDigits(WidgetLooks.western(HomeWidget.PRAYER)))

private fun RemoteViews.paintCell(
    ground: WidgetTone,
    ink: WidgetTone,
) = paint(HomeWidget.PRAYER) {
    ground(R.id.prayer_cell, ground)
    text(R.id.prayer_cell_name, ink)
    text(R.id.prayer_cell_time, ink)
}

/** The sun or the moon as it stands at [prayer], the next one: the first of the day too when it is tomorrow's. */
@DrawableRes
internal fun ReminderDay.icon(prayer: PrayerTime): Int = ICONS[prayers.indexOf(prayer).coerceAtLeast(0)]

private val HERO_TEXTS = listOf(R.id.prayer_place, R.id.prayer_name, R.id.prayer_time, R.id.city_clock)

private val ICONS =
    listOf(
        R.drawable.widget_sun_dawn,
        R.drawable.widget_sun_noon,
        R.drawable.widget_sun_afternoon,
        R.drawable.widget_sun_set,
        R.drawable.widget_moon,
    )

private val COLUMNS =
    listOf(
        R.drawable.widget_tile_right,
        R.drawable.widget_tile_middle,
        R.drawable.widget_tile_middle,
        R.drawable.widget_tile_middle,
        R.drawable.widget_tile_left,
    )

private val ROWS =
    listOf(
        R.drawable.widget_tile_top,
        R.drawable.widget_tile_middle,
        R.drawable.widget_tile_middle,
        R.drawable.widget_tile_middle,
        R.drawable.widget_tile_bottom,
    )

/** In dp: from it on the name and the time fit beside each other in the larger size. */
private const val ROOMY = 320

/** In sp. */
private const val HERO_TEXT = 22f
private const val ROOMY_HERO_TEXT = 28f
