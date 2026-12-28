package com.haithamassoli.aywabayan.reading

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Size
import android.util.TypedValue
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.reminders.ReminderReceiver
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.widgets.LOW
import com.haithamassoli.aywabayan.widgets.NARROW
import com.haithamassoli.aywabayan.widgets.TALL
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.message
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.panel
import com.haithamassoli.aywabayan.widgets.ringText
import com.haithamassoli.aywabayan.widgets.show
import kotlin.math.min

/**
 * Draws «وردي»: today's ring, the name with what is asked, the +, and the days of the week where it is wide enough.
 * The colours and the digits are those of its look.
 */
internal class WirdWidgetViews(
    private val context: Context,
) {
    private val letters = context.resources.getStringArray(R.array.widget_daily_wird_letters)
    private val weekdays = context.resources.getStringArray(R.array.widget_daily_wird_weekdays)

    /** [days] as delivered: empty without a wird, `null` when nothing was delivered yet. */
    fun wird(
        days: List<WirdCardDay>?,
        today: Int,
        size: Size,
    ): RemoteViews {
        val open = context.linkIntent(AppShortcut.WIRD.id)
        val week = days?.weekOf(today)
        return when {
            days?.isEmpty() == true -> {
                context
                    .panel(
                        R.layout.widget_daily_wird_start,
                        open,
                        HomeWidget.DAILY_WIRD,
                        WidgetTone.PRIMARY,
                    ).apply {
                        show(R.id.wird_badge, size.height >= LOW)
                        paint(HomeWidget.DAILY_WIRD) {
                            icon(R.id.widget_decor, WidgetTone.TEXT)
                            badge(R.id.wird_badge)
                            text(R.id.wird_title, WidgetTone.ON_PRIMARY)
                            text(R.id.wird_hint, WidgetTone.ON_PRIMARY)
                        }
                    }
            }

            // Also past the days delivered, when the app was not opened for weeks.
            week == null -> {
                context.message(R.string.widget_open_to_update, open, HomeWidget.DAILY_WIRD)
            }

            size.height < LOW && size.width < NARROW -> {
                val side = min(size.height - PANEL, size.width - PANEL - LOW_ADD)
                context.panel(R.layout.widget_daily_wird_low, open, HomeWidget.DAILY_WIRD).apply {
                    show(week.today, side)
                    pad(context, size)
                    pad(context, size, LOW_ADD_PADDING, R.id.wird_add, TINY_ADD_PADDING)
                }
            }

            size.width >= NARROW && size.height < TALL -> {
                wide(week, size, open)
            }

            else -> {
                high(week, size, open)
            }
        }
    }

    /** One cell high it drops the week. */
    private fun wide(
        week: WirdWeek,
        size: Size,
        open: PendingIntent,
    ): RemoteViews {
        val low = size.height < LOW
        val room = size.height - PANEL
        return context.panel(R.layout.widget_daily_wird, open, HomeWidget.DAILY_WIRD).apply {
            val high = if (low) room else (room - WEEK_GAP) * RING_PART / RING_AND_WEEK
            show(week.today, min(MAX_RING, min(high, size.width - PANEL - WIDE_ADD - NAME)))
            named(week.today)
            showWeek(week, !low)
            pad(context, size)
            pad(context, size, WIDE_ADD_PADDING, R.id.wird_add, TINY_ADD_PADDING)
        }
    }

    /** Two cells wide it has no room for the week. */
    private fun high(
        week: WirdWeek,
        size: Size,
        open: PendingIntent,
    ): RemoteViews {
        val weekly = size.width >= NARROW
        val room = size.height - PANEL - BOTTOM_ROW - if (weekly) WEEK_ROW else 0
        return context.panel(R.layout.widget_daily_wird_small, open, HomeWidget.DAILY_WIRD).apply {
            show(week.today, min(MAX_HIGH_RING, min(size.width - PANEL, room)))
            named(week.today)
            showWeek(week, weekly)
        }
    }

    private fun RemoteViews.named(day: WirdCardDay) {
        setTextViewText(R.id.wird_detail, day.detail.digits())
        paint(HomeWidget.DAILY_WIRD) {
            text(R.id.wird_title, WidgetTone.TEXT)
            text(R.id.wird_detail, WidgetTone.SECONDARY_TEXT)
        }
    }

    /** Those the reader chose for «وردي». */
    private fun String.digits(): String = displayDigits(WidgetLooks.western(HomeWidget.DAILY_WIRD))

    /** [side] is the ring's, in dp. */
    private fun RemoteViews.show(
        day: WirdCardDay,
        side: Int,
    ) {
        // Without an amount the ring is whole once anything was read, as the day is then done.
        showRing(
            when {
                day.target > 0 -> day.value.toFloat() / day.target
                day.mark == DayMark.DONE -> 1f
                else -> 0f
            },
            (side * context.resources.displayMetrics.density).toInt(),
        )
        val value = day.value.toString().digits()
        setTextViewText(R.id.wird_number, value)
        setTextViewTextSize(R.id.wird_number, TypedValue.COMPLEX_UNIT_DIP, ringText(side, value))
        setContentDescription(
            R.id.wird_number,
            if (day.target > 0) {
                context.getString(R.string.widget_wird_count_spoken, value, day.target.toString().digits())
            } else {
                value
            },
        )
        // A surah is read or it is not: the tap that is left opens «وردي», where it is marked.
        show(R.id.wird_add, day.tap != "surah")
        setOnClickPendingIntent(R.id.wird_add, add(day))
        setContentDescription(R.id.wird_add, addLabel(day))
        paint(HomeWidget.DAILY_WIRD) {
            ring(R.id.wird_number)
            badge(R.id.wird_add)
        }
    }

    /** One cell a day, from the right as the week is read. */
    private fun RemoteViews.showWeek(
        week: WirdWeek,
        shown: Boolean,
    ) {
        show(R.id.wird_days, shown)
        // A launcher can reuse the previous views, with the cells added to them.
        removeAllViews(R.id.wird_days)
        if (!shown) return
        week.days.forEachIndexed { index, day ->
            addView(R.id.wird_days, cell(index, day, day?.day == week.today.day))
        }
    }

    private fun cell(
        index: Int,
        day: WirdCardDay?,
        today: Boolean,
    ): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_daily_wird_day).apply {
            val mark = day?.mark ?: DayMark.REST
            show(day, mark)
            setInt(
                R.id.wird_day,
                "setBackgroundResource",
                when {
                    today -> R.drawable.widget_tile_today
                    index == 0 -> R.drawable.widget_tile_right
                    index == weekdays.lastIndex -> R.drawable.widget_tile_left
                    else -> R.drawable.widget_tile_middle
                },
            )
            show(R.id.wird_day_label, !today)
            show(R.id.wird_day_today, today)
            setTextViewText(if (today) R.id.wird_day_today else R.id.wird_day_label, letters[index])
            setContentDescription(
                R.id.wird_day,
                context.getString(R.string.widget_daily_wird_day, weekdays[index], context.getString(mark.spoken)),
            )
            paint(HomeWidget.DAILY_WIRD) {
                ground(R.id.wird_day, if (today) WidgetTone.PRIMARY else WidgetTone.TILE)
                text(R.id.wird_day_label, WidgetTone.SECONDARY_TEXT)
                text(R.id.wird_day_today, WidgetTone.ON_PRIMARY)
                progress(R.id.wird_day_ring, done = WidgetTone.ACCENT, rest = WidgetTone.TEXT)
            }
        }

    /** The ring as far as the day went, or the check or the dash in its place. */
    private fun RemoteViews.show(
        day: WirdCardDay?,
        mark: DayMark,
    ) {
        val ring = mark == DayMark.PART || mark == DayMark.EMPTY
        show(R.id.wird_day_ring, ring)
        show(R.id.wird_day_mark, !ring)
        if (ring && day != null) {
            val max = day.target.coerceAtLeast(1)
            setProgressBar(R.id.wird_day_ring, max, day.value.coerceAtMost(max), false)
        } else {
            setImageViewResource(
                R.id.wird_day_mark,
                if (mark == DayMark.DONE) R.drawable.widget_day_done else R.drawable.widget_day_rest,
            )
            paint(HomeWidget.DAILY_WIRD) {
                if (mark == DayMark.DONE) {
                    // In two parts, as a tint covers the whole of a drawable.
                    setInt(R.id.wird_day_mark, "setBackgroundResource", R.drawable.widget_pill)
                    setImageViewResource(R.id.wird_day_mark, R.drawable.widget_day_check)
                    badge(R.id.wird_day_mark)
                } else {
                    setInt(R.id.wird_day_mark, "setBackgroundResource", 0)
                    icon(R.id.wird_day_mark, WidgetTone.SECONDARY_TEXT)
                }
            }
        }
    }

    /** A broadcast, not the app: the + writes to the record and redraws without opening anything. */
    private fun add(day: WirdCardDay): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java)
                .setAction(WIRD_ADD)
                .putExtra(EXTRA_TAP, day.tap)
                .putExtra(EXTRA_STEP, day.step),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun addLabel(day: WirdCardDay): String {
        val step = day.step.toString().digits()
        return when (day.tap) {
            "pages" -> context.getString(R.string.widget_daily_wird_add_page)
            "tafsir" -> context.getString(R.string.widget_daily_wird_add_tafsir, step)
            else -> context.getString(R.string.widget_daily_wird_add_minutes, step)
        }
    }

    private val DayMark.spoken: Int
        get() =
            when (this) {
                DayMark.DONE -> R.string.widget_daily_wird_day_done
                DayMark.PART -> R.string.widget_daily_wird_day_part
                DayMark.EMPTY -> R.string.widget_daily_wird_day_empty
                DayMark.REST -> R.string.widget_daily_wird_day_rest
            }

    private companion object {
        /** In dp: the padding of the panels, the row under the ring of the small one, and the gap over the week. */
        const val PANEL = 16
        const val BOTTOM_ROW = 64
        const val WEEK_ROW = 88
        const val WEEK_GAP = 6

        /** In dp: the + of the low one with its gap, and what the ring of the high one grows to. */
        const val LOW_ADD = 64
        const val MAX_HIGH_RING = 220

        /** In dp: the + of the wide one, and the least room for «وردي» between it and the ring with its gaps. */
        const val WIDE_ADD = 64
        const val NAME = 84

        /** In dp: around the icon of the +, as the layouts have it, and one cell high on a phone held sideways. */
        const val WIDE_ADD_PADDING = 18
        const val LOW_ADD_PADDING = 14
        const val TINY_ADD_PADDING = 8

        /** The ring's share of the height it has with the week, as `widget_daily_wird` weighs them. */
        const val RING_PART = 3
        const val RING_AND_WEEK = 5
    }
}
