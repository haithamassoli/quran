package com.haithamassoli.aywabayan.reading

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Size
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.reminders.ReminderReceiver
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.WirdLink
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay

/**
 * Draws «وردي» in the panel of the other widgets: two cells wide, the ring and the + over the name; four, the days of
 * the week under them as well. Every colour is a resource the layouts name, so a launcher that turns to night mode
 * recolours it without the app.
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
        val open = context.linkIntent(WirdLink.id)
        val week = days?.weekOf(today)
        return when {
            days?.isEmpty() == true -> {
                panel(R.layout.widget_daily_wird_start, open)
            }

            // Also past the days delivered, when the app was not opened for weeks.
            week == null -> {
                message(open)
            }

            size.width >= NARROW -> {
                panel(R.layout.widget_daily_wird, open).apply {
                    show(week.today, size.textScale)
                    showWeek(week, size.height >= WEEK_HEIGHT)
                }
            }

            else -> {
                panel(R.layout.widget_daily_wird_small, open).apply { show(week.today, size.textScale) }
            }
        }
    }

    private fun RemoteViews.show(
        day: WirdCardDay,
        scale: Float,
    ) {
        // Without an amount the ring is whole once anything was read, as the day is then done.
        val max = day.target.coerceAtLeast(1)
        val progress =
            when {
                day.target > 0 -> day.value.coerceAtMost(day.target)
                day.mark == DayMark.DONE -> max
                else -> 0
            }
        setProgressBar(R.id.wird_ring, max, progress, false)
        val value = day.value.toArabicIndicDigits()
        setTextViewText(R.id.wird_number, value)
        setContentDescription(
            R.id.wird_number,
            if (day.target > 0) {
                context.getString(R.string.widget_wird_count_spoken, value, day.target.toArabicIndicDigits())
            } else {
                value
            },
        )
        setTextViewText(R.id.wird_detail, day.detail)
        setTextViewTextSize(R.id.wird_title, TypedValue.COMPLEX_UNIT_SP, TITLE * scale)
        setTextViewTextSize(R.id.wird_detail, TypedValue.COMPLEX_UNIT_SP, DETAIL * scale)
        setOnClickPendingIntent(R.id.wird_add, add(day))
        setContentDescription(R.id.wird_add, addLabel(day))
    }

    /** One cell a day, from the right as the week is read. */
    private fun RemoteViews.showWeek(
        week: WirdWeek,
        shown: Boolean,
    ) {
        setViewVisibility(R.id.wird_days, if (shown) View.VISIBLE else View.GONE)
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
            setViewVisibility(R.id.wird_day_label, if (today) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.wird_day_today, if (today) View.VISIBLE else View.GONE)
            setTextViewText(if (today) R.id.wird_day_today else R.id.wird_day_label, letters[index])
            setContentDescription(
                R.id.wird_day,
                context.getString(R.string.widget_daily_wird_day, weekdays[index], context.getString(mark.spoken)),
            )
        }

    /** The ring as far as the day went, or the check or the dash in its place. */
    private fun RemoteViews.show(
        day: WirdCardDay?,
        mark: DayMark,
    ) {
        val ring = mark == DayMark.PART || mark == DayMark.EMPTY
        setViewVisibility(R.id.wird_day_ring, if (ring) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.wird_day_mark, if (ring) View.GONE else View.VISIBLE)
        if (ring && day != null) {
            val max = day.target.coerceAtLeast(1)
            setProgressBar(R.id.wird_day_ring, max, day.value.coerceAtMost(max), false)
        } else {
            setImageViewResource(
                R.id.wird_day_mark,
                if (mark == DayMark.DONE) R.drawable.widget_day_done else R.drawable.widget_day_rest,
            )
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
        val step = day.step.toArabicIndicDigits()
        return when (day.tap) {
            "pages" -> context.getString(R.string.widget_daily_wird_add_page)
            "tafsir" -> context.getString(R.string.widget_daily_wird_add_tafsir, step)
            else -> context.getString(R.string.widget_daily_wird_add_minutes, step)
        }
    }

    private fun message(tap: PendingIntent): RemoteViews =
        panel(R.layout.widget_quote, tap).apply {
            setTextViewText(R.id.quote, context.getString(R.string.widget_open_to_update))
        }

    private fun panel(
        layout: Int,
        tap: PendingIntent,
    ): RemoteViews = RemoteViews(context.packageName, layout).apply { setOnClickPendingIntent(R.id.widget_panel, tap) }

    private val DayMark.spoken: Int
        get() =
            when (this) {
                DayMark.DONE -> R.string.widget_daily_wird_day_done
                DayMark.PART -> R.string.widget_daily_wird_day_part
                DayMark.EMPTY -> R.string.widget_daily_wird_day_empty
                DayMark.REST -> R.string.widget_daily_wird_day_rest
            }

    private companion object {
        /** In dp: below it, the + and the ring take the width and the name goes under them. */
        const val NARROW = 220

        /** In dp: below it, a widget four cells wide but one high has no room for the week. */
        const val WEEK_HEIGHT = 100

        /** In sp. */
        const val TITLE = 17f
        const val DETAIL = 14f
    }
}
