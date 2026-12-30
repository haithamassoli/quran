package com.haithamassoli.aywabayan.reading

import android.content.Context
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.show
import kotlin.math.min

/** Draws the days of the week in «وردي». */
internal class WirdWeekViews(
    context: Context,
) : WirdWidgetTexts(context) {
    private val letters = context.resources.getStringArray(R.array.widget_daily_wird_letters)
    private val weekdays = context.resources.getStringArray(R.array.widget_daily_wird_weekdays)

    /** One cell a day, from the right as the week is read. */
    fun show(
        views: RemoteViews,
        week: WirdWeek,
        shown: Boolean,
    ) {
        views.show(R.id.wird_days, shown)
        // A launcher can reuse the previous views, with the cells added to them.
        views.removeAllViews(R.id.wird_days)
        if (!shown) return
        week.days.forEachIndexed { index, day ->
            views.addView(R.id.wird_days, cell(index, day, day?.day == week.today.day))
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
            // The cells keep their height, so their letters stop growing where a mark still fits under them.
            val letter = if (today) R.id.wird_day_today else R.id.wird_day_label
            text(letter, letters[index], LABEL_TEXT * min(scale, LETTER_SCALE))
            setContentDescription(R.id.wird_day, pair(weekdays[index], context.getString(mark.spoken)))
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
            setProgressBar(R.id.wird_day_ring, PERCENT, (day.share * PERCENT).toInt(), false)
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

    private val DayMark.spoken: Int
        get() =
            when (this) {
                DayMark.DONE -> R.string.widget_daily_wird_day_done
                DayMark.PART -> R.string.widget_daily_wird_day_part
                DayMark.EMPTY -> R.string.widget_daily_wird_day_empty
                DayMark.REST -> R.string.widget_daily_wird_day_rest
            }

    private companion object {
        const val LETTER_SCALE = 1.2f
        const val PERCENT = 100
    }
}
