package com.haithamassoli.aywabayan.reading

import android.app.PendingIntent
import android.content.Context
import android.util.Size
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import com.haithamassoli.aywabayan.widgets.LOW
import com.haithamassoli.aywabayan.widgets.NARROW
import com.haithamassoli.aywabayan.widgets.TALL
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.panel
import com.haithamassoli.aywabayan.widgets.show
import kotlin.math.max
import kotlin.math.min

/** Draws one wird in «وردي» with its ring, or a day with none left to read. */
internal class WirdLoneViews(
    context: Context,
    private val days: WirdWeekViews,
) : WirdWidgetParts(context) {
    /** [finished] is what stands there once it is done, when it is all there is. */
    fun only(
        row: WirdCardRow,
        size: Size,
        finished: String? = null,
    ): LoneWird {
        // Four cells wide there is a second line for the pages, and three cells high the first has room for them.
        val pages = size.width >= NARROW && size.height >= PAGES_HEIGHT
        val between = if (size.height < TALL) "\n" else null
        val done = row.state == DONE
        val waits = row.state == REST
        // The pages of a surah marked as read elsewhere were not read here, and it is whole all the same.
        val value = if (done && row.surah) max(row.value, row.target) else row.value
        val number = if (waits) context.getString(R.string.widget_daily_wird_no_count) else value.toString().digits()
        return LoneWird(
            title = row.name,
            line = finished.takeIf { done } ?: line(row, pages, between),
            fraction =
                when {
                    done -> 1f

                    row.target > 0 -> value.toFloat() / row.target

                    // Without an amount the ring is whole once anything was read, as nothing is left of the day.
                    else -> if (row.value > 0) 1f else 0f
                },
            number = number,
            spoken =
                if (row.target > 0) {
                    context
                        .getString(R.string.widget_wird_count_spoken, value.toString(), row.target.toString())
                        .digits()
                } else {
                    number
                },
            tap = go(row),
            row = row.takeUnless { waits },
        )
    }

    /** One cell high it has room for one line. */
    fun finished(
        day: WirdCardDay,
        size: Size,
    ): LoneWird =
        LoneWird(
            title = if (size.height < LOW) day.finished else context.getString(R.string.widget_daily_wird),
            line = day.finished,
            fraction = 1f,
            number = day.done.toString().digits(),
            spoken = stand(day),
            tap = open(),
        )

    /** A day that asks for nothing: why, and what comes next. */
    fun resting(day: WirdCardDay): LoneWird =
        LoneWird(
            title = day.note,
            line =
                day.rows
                    .firstOrNull()
                    ?.let { waiting(it) }
                    .orEmpty(),
            fraction = 0f,
            number = context.getString(R.string.widget_daily_wird_no_count),
            spoken = day.note,
            tap = open(),
        )

    /**
     * [stand] is how the whole day goes, where it is more than the wird shown. With [adds] a high one leads to the ready
     * wirds.
     */
    fun alone(
        week: WirdWeek,
        shown: LoneWird,
        size: Size,
        stand: String = "",
        adds: Boolean = false,
    ): RemoteViews =
        when {
            size.width >= NARROW && size.height < TALL -> wide(week, shown, size)
            size.height < LOW -> low(shown, size)
            else -> high(week, shown, size, stand, adds)
        }

    private fun low(
        shown: LoneWird,
        size: Size,
    ): RemoteViews {
        val named = size.height >= NAMED_LOW
        val head = if (named) (LOW_NAME * min(scale, HEADER_SCALE)).toInt() else 0
        return context.panel(R.layout.widget_daily_wird_low, shown.tap, HomeWidget.DAILY_WIRD).apply {
            val beside = size.width - PANEL - 2 * BUTTON
            val undo = shown.row?.canGoBack == true && (beside >= LEAST_RING || (named && beside >= -BUTTON_GAP))
            // Without room for the ring beside two buttons, the name says how much was read.
            val ringed = !undo || beside >= LEAST_RING
            val across = size.width - PANEL - shown.buttons(undo)
            show(R.id.wird_ring_frame, ringed)
            if (ringed) ring(shown.fraction, shown.number, shown.spoken, min(size.height - PANEL - head, across))
            show(R.id.wird_title, named)
            val most = min(scale, HEADER_SCALE)
            val title =
                if (ringed) {
                    shown.title
                } else {
                    context.getString(R.string.widget_daily_wird_with_pages, shown.title, shown.number)
                }
            text(R.id.wird_title, title, ROW_NAME * fitted(title, ROW_NAME, size.width - PANEL, most))
            removeAllViews(R.id.wird_buttons)
            shown.row?.let { buttons(R.id.wird_buttons, it, undo) }
            pad(context, size)
            paint(HomeWidget.DAILY_WIRD) { text(R.id.wird_title, WidgetTone.TEXT) }
        }
    }

    /** One cell high it drops the week. */
    private fun wide(
        week: WirdWeek,
        shown: LoneWird,
        size: Size,
    ): RemoteViews {
        val low = size.height < LOW
        val room = size.height - PANEL
        val undo = shown.row?.canGoBack == true
        // Its line says what was read as well, and two buttons take the room of the ring in a narrow one.
        val ringed = !undo || size.width >= UNDO_WIDE
        val buttons = shown.buttons(undo)
        val across = size.width - PANEL - TEXT_MARGINS - buttons
        val high = if (low) room else (room - WEEK_GAP) * RING_PART / RING_AND_WEEK
        val largest = min(MAX_RING, min(high, across - (NAME_ROOM * min(scale, HEADER_SCALE)).toInt()))
        val side = if (ringed) largest else 0
        return context.panel(R.layout.widget_daily_wird, shown.tap, HomeWidget.DAILY_WIRD).apply {
            show(R.id.wird_ring_frame, ringed)
            if (ringed) ring(shown.fraction, shown.number, shown.spoken, side)
            // The name and two lines under it, in the height of the ring.
            val named = if (ringed) shown else shown.counted(size)
            named(named, WIDE_NAME, across - side, min(scale, high / WIDE_LINES), undo)
            val spare = ((high - HIGHEST_WIDE) / 2 * density).toInt().coerceAtLeast(0)
            setViewPadding(R.id.wird_buttons, 0, spare, 0, spare)
            days.show(this, week, !low)
            pad(context, size)
        }
    }

    /**
     * Two cells wide it has no room for the week, nor for a name beside two buttons: with a − the name goes over the
     * ring, which says what was read.
     */
    private fun high(
        week: WirdWeek,
        shown: LoneWird,
        size: Size,
        stand: String,
        adds: Boolean,
    ): RemoteViews {
        val weekly = size.width >= NARROW
        val undo = shown.row?.canGoBack == true
        val over = if (undo && !weekly) shown.title else stand
        val head = if (over.isEmpty()) 0 else (LOW_NAME * min(scale, HEADER_SCALE)).toInt()
        val under = size.height - PANEL - BOTTOM_ROW - head - if (weekly) WEEK_ROW else 0
        val link = adds && weekly && under - BUTTON >= LINKED_RING
        val room = if (link) under - BUTTON else under
        val buttons = shown.buttons(undo)
        return context.panel(R.layout.widget_daily_wird_small, shown.tap, HomeWidget.DAILY_WIRD).apply {
            show(R.id.wird_stand, over.isNotEmpty())
            text(R.id.wird_stand, over, LABEL_TEXT * min(scale, HEADER_SCALE))
            ring(shown.fraction, shown.number, shown.spoken, min(MAX_HIGH_RING, min(size.width - PANEL, room)))
            named(shown, HIGH_NAME, size.width - PANEL - HIGH_MARGINS - buttons, min(scale, HIGH_SCALE), undo)
            show(R.id.wird_title, !undo || weekly)
            show(R.id.wird_detail, shown.line.isNotEmpty() && (!undo || weekly))
            days.show(this, week, weekly)
            adding(link)
            paint(HomeWidget.DAILY_WIRD) { text(R.id.wird_stand, WidgetTone.SECONDARY_TEXT) }
        }
    }

    /** Without the ring its line has to say how much was read, also of one that is done and can be added to. */
    private fun LoneWird.counted(size: Size): LoneWird {
        val done = row?.takeIf { it.state == DONE } ?: return this
        val counted =
            if (size.height >= PAGES_HEIGHT) {
                line + "\n" + read(done)
            } else {
                context.getString(R.string.widget_daily_wird_with_pages, line, read(done))
            }
        return LoneWird(title, counted, fraction, number, spoken, tap, row)
    }

    /** The width of its buttons, in dp. */
    private fun LoneWird.buttons(undo: Boolean): Int =
        when {
            row == null -> 0
            undo -> 2 * BUTTON
            else -> BUTTON
        }

    /** The name, [largest] sp or as large as [room] dp lets it be, what stands under it, and the buttons. */
    private fun RemoteViews.named(
        shown: LoneWird,
        largest: Float,
        room: Int,
        most: Float,
        undo: Boolean,
    ) {
        text(R.id.wird_title, shown.title, largest * fitted(shown.title, largest, room, most))
        val longest = shown.line.lines().maxBy { it.length }
        text(R.id.wird_detail, shown.line, LABEL_TEXT * fitted(longest, LABEL_TEXT, room, most))
        show(R.id.wird_detail, shown.line.isNotEmpty())
        removeAllViews(R.id.wird_buttons)
        shown.row?.let { buttons(R.id.wird_buttons, it, undo) }
        paint(HomeWidget.DAILY_WIRD) {
            text(R.id.wird_title, WidgetTone.TEXT)
            text(R.id.wird_detail, WidgetTone.SECONDARY_TEXT)
        }
    }

    private companion object {
        /** In dp: the row under the ring of the high one with its margins. */
        const val BOTTOM_ROW = 64
        const val HIGH_MARGINS = 12

        /** In dp: the week under the high one, and the gap over that of the wide one. */
        const val WEEK_ROW = 88
        const val WEEK_GAP = 6

        /** In dp: the least ring of the high one over the way to the ready wirds. */
        const val LINKED_RING = 84

        /** In dp: what the ring of the high one grows to, and the least height for a name over the low one. */
        const val MAX_HIGH_RING = 220
        const val NAMED_LOW = 90

        /** In dp: the least ring of the low one beside two buttons, and the gap in each that may be cut off. */
        const val LEAST_RING = 48
        const val BUTTON_GAP = 2

        /** In dp: the margins of the name in the wide one, and the least width for its ring beside a −. */
        const val TEXT_MARGINS = 24
        const val UNDO_WIDE = 300

        /** In dp: what the buttons of the wide one grow to, and the least height for the pages under its first line. */
        const val HIGHEST_WIDE = 96
        const val PAGES_HEIGHT = 84

        /** The ring's share of the height it has with the week, as `widget_daily_wird` weighs them. */
        const val RING_PART = 3
        const val RING_AND_WEEK = 5

        /** In dp, at the usual size of the system's texts. */
        const val WIDE_NAME = 20f
        const val HIGH_NAME = 17f

        /** In dp at the usual size: the name with two lines under it. And the most the texts of the high one grow. */
        const val WIDE_LINES = 64f
        const val HIGH_SCALE = 1.35f
    }
}

/** What the layouts of one wird show: a wird, or a day with none left to read. */
internal class LoneWird(
    val title: String,
    val line: String,
    val fraction: Float,
    val number: String,
    val spoken: String,
    val tap: PendingIntent,
    /** The one its buttons are of. */
    val row: WirdCardRow? = null,
)
