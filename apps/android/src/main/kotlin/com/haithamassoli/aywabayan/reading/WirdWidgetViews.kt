package com.haithamassoli.aywabayan.reading

import android.content.Context
import android.util.Size
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.WirdAddLink
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.widgets.LOW
import com.haithamassoli.aywabayan.widgets.NARROW
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.message
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.panel
import com.haithamassoli.aywabayan.widgets.show
import kotlin.math.min

/**
 * Draws «وردي»: the wirds of the day (WirdListViews), or one alone (WirdLoneViews) where there is room for no more, there
 * is no other, or the reader chose it for the copy. The colours and the digits are those of its look.
 */
internal class WirdWidgetViews(
    context: Context,
) : WirdWidgetTexts(context) {
    private val days = WirdWeekViews(context)
    private val list = WirdListViews(context, days)
    private val lone = WirdLoneViews(context, days)

    /**
     * [days] as delivered: empty without a wird, `null` when nothing was delivered yet. [pin] is the id of the one wird
     * to show; those of the day come in its place once the reader gave it up.
     */
    fun wird(
        days: List<WirdCardDay>?,
        today: Int,
        size: Size,
        pin: String? = null,
    ): RemoteViews {
        val week = days?.weekOf(today)
        return when {
            days?.isEmpty() == true -> start(size)

            // Also past the days delivered, when the app was not opened for weeks.
            week == null -> context.message(R.string.widget_open_to_update, open(), HomeWidget.DAILY_WIRD)

            else -> day(week, size, pin)
        }
    }

    private fun day(
        week: WirdWeek,
        size: Size,
        pin: String?,
    ): RemoteViews {
        val day = week.today
        val rows = day.asked()
        val pinned = day.pinned(pin)
        if (pinned == null && rows.size > 1 && size.width >= NARROW) return list.list(week, rows, size)
        val shown =
            when {
                pinned != null -> lone.only(pinned, size, day.finished.takeIf { rows == listOf(pinned) })
                rows.isEmpty() -> lone.resting(day)
                rows.size == 1 -> lone.only(rows.single(), size, day.finished)
                day.state == DONE -> lone.finished(day, size)
                else -> lone.only(rows.first(), size)
            }
        // How the whole day goes, over the first of its wirds.
        val one = pinned != null || rows.size <= 1 || day.state == DONE
        return lone.alone(
            week,
            shown,
            size,
            stand = if (one) "" else stand(day),
            adds = pinned == null && rows.size == 1,
        )
    }

    private fun start(size: Size): RemoteViews =
        context
            .panel(
                R.layout.widget_daily_wird_start,
                context.linkIntent(WirdAddLink.id),
                HomeWidget.DAILY_WIRD,
                WidgetTone.PRIMARY,
            ).apply {
                show(R.id.wird_badge, size.height >= LOW)
                pad(context, size, START_PADDING, R.id.wird_start, START_TIGHT)
                val room = size.width - 2 * START_PADDING
                val title = context.getString(R.string.widget_daily_wird_start)
                val most = min(scale, HEADER_SCALE)
                text(R.id.wird_title, title, START_TITLE * fitted(title, START_TITLE, room, most))
                // Two lines where it is narrow, and none in one cell of a phone held sideways.
                show(R.id.wird_hint, size.height >= START_HINT)
                text(R.id.wird_hint, context.getString(R.string.widget_daily_wird_start_hint), LABEL_TEXT * most)
                paint(HomeWidget.DAILY_WIRD) {
                    icon(R.id.widget_decor, WidgetTone.TEXT)
                    badge(R.id.wird_badge)
                    text(R.id.wird_title, WidgetTone.ON_PRIMARY)
                    text(R.id.wird_hint, WidgetTone.ON_PRIMARY)
                }
            }

    private companion object {
        /** In dp: the padding of `widget_daily_wird_start`, that of a tiny one, and the least height for its hint. */
        const val START_PADDING = 14
        const val START_TIGHT = 8
        const val START_HINT = 100

        /** In dp, at the usual size of the system's texts. */
        const val START_TITLE = 24f
    }
}
