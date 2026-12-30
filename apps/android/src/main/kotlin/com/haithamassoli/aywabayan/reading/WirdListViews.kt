package com.haithamassoli.aywabayan.reading

import android.content.Context
import android.util.Size
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.WirdAddLink
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.fontScale
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.panel
import com.haithamassoli.aywabayan.widgets.show
import kotlin.math.min

/** Draws the wirds of a day in «وردي», each with its buttons, as many as the size holds (WirdGrid). */
internal class WirdListViews(
    context: Context,
    private val days: WirdWeekViews,
) : WirdWidgetParts(context) {
    fun list(
        week: WirdWeek,
        rows: List<WirdCardRow>,
        size: Size,
    ): RemoteViews {
        val day = week.today
        val next = day.rows.firstOrNull { it.state == REST }
        val grid = wirdGrid(rows.size, size.width, size.height, context.fontScale, waiting = next != null)
        val layout = if (grid.headed) R.layout.widget_daily_wird_list else R.layout.widget_daily_wird_list_low
        return context.panel(layout, open(), HomeWidget.DAILY_WIRD).apply {
            pad(context, size)
            if (grid.headed) {
                head(week, grid)
                val left = rows.size - grid.shown
                val note = if (left > 0) more(left) else next?.let { waiting(it) }
                show(R.id.wird_note, grid.note)
                text(R.id.wird_note, note.orEmpty(), LABEL_TEXT * min(scale, HEADER_SCALE))
                val spare = grid.spare - if (grid.link) BUTTON else 0
                setViewPadding(R.id.wird_rows, 0, 0, 0, (spare * density).toInt())
                show(R.id.wird_new, grid.link)
                text(
                    R.id.wird_new,
                    context.getString(R.string.widget_daily_wird_new),
                    LABEL_TEXT * min(scale, HEADER_SCALE),
                )
                setOnClickPendingIntent(R.id.wird_new, context.linkIntent(WirdAddLink.id))
            } else {
                val done = context.getString(R.string.widget_wird_count, day.done.toString(), day.asked.toString())
                val none = context.getString(R.string.widget_daily_wird_no_count)
                // Open and paused wirds are not counted.
                ring(day.share.toFloat(), if (day.asked > 0) done.digits() else none, stand(day), grid.side)
            }
            // A launcher can reuse the previous views, with the rows added to them.
            removeAllViews(R.id.wird_rows)
            for (cells in rows.take(grid.shown).chunked(grid.columns)) {
                val line = RemoteViews(context.packageName, R.layout.widget_daily_wird_line)
                for (cell in cells) line.addView(R.id.wird_line, row(cell, grid))
                addView(R.id.wird_rows, line)
            }
        }
    }

    private fun RemoteViews.head(
        week: WirdWeek,
        grid: WirdGrid,
    ) {
        // Its row has the height of the text at the most the grid counts with.
        val most = min(scale, HEADER_SCALE)
        text(R.id.wird_title, context.getString(R.string.widget_daily_wird), HEADER_TEXT * most)
        text(R.id.wird_stand, stand(week.today), LABEL_TEXT * most)
        days.show(this, week, grid.week)
        paint(HomeWidget.DAILY_WIRD) {
            text(R.id.wird_title, WidgetTone.TEXT)
            text(R.id.wird_stand, WidgetTone.SECONDARY_TEXT)
            text(R.id.wird_note, WidgetTone.SECONDARY_TEXT)
            text(R.id.wird_new, WidgetTone.ACCENT)
        }
    }

    private fun more(wirds: Int): String =
        when (wirds) {
            1 -> context.getString(R.string.widget_daily_wird_more_one)
            2 -> context.getString(R.string.widget_daily_wird_more_two)
            else -> context.getString(R.string.widget_daily_wird_more, wirds.toString()).digits()
        }

    private fun row(
        row: WirdCardRow,
        grid: WirdGrid,
    ): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_daily_wird_row).apply {
            val done = row.state == DONE
            // As large as the reader has them, a little larger in a high row, and never more than two lines of the row.
            // In a high row they and the buttons stop growing, in the middle of it.
            val high = min(grid.cellHeight, (HIGHEST_ROW * min(scale, HEADER_SCALE)).toInt())
            val grown = min(scale * MOST_GROWTH, (high - ROW_GAP) / ROW_LINES)
            val room = grid.cellWidth - ROW_PADDING - BUTTON
            val undo = row.canGoBack && room - BUTTON >= NAME_ROOM * scale
            val texts = room - if (undo) BUTTON else 0
            text(R.id.wird_row_name, row.name, ROW_NAME * fitted(row.name, ROW_NAME, texts, grown))
            val line = line(row, pages = texts >= PAGES_ROOM * grown)
            text(R.id.wird_row_line, line, ROW_LINE * fitted(line, ROW_LINE, texts, grown))
            show(R.id.wird_row_done, done)
            setOnClickPendingIntent(R.id.wird_row, go(row))
            val spare = ((grid.cellHeight - high) / 2 * density).toInt()
            setViewPadding(R.id.wird_row, (ROW_END * density).toInt(), spare, (ROW_START * density).toInt(), spare)
            buttons(R.id.wird_row, row, undo)
            paint(HomeWidget.DAILY_WIRD) {
                ground(R.id.wird_row, WidgetTone.TILE)
                text(R.id.wird_row_name, WidgetTone.TEXT)
                text(R.id.wird_row_line, WidgetTone.SECONDARY_TEXT)
                icon(R.id.wird_row_done, WidgetTone.ACCENT)
            }
        }

    private companion object {
        /** In dp: what a row keeps from its cell, and the least room for the pages. */
        const val ROW_GAP = 6
        const val ROW_PADDING = 22
        const val PAGES_ROOM = 150

        /** In dp: the padding of a row at its start, the right, and beside its buttons, and what a row fills at the most. */
        const val ROW_START = 12
        const val ROW_END = 4
        const val HIGHEST_ROW = 60

        /** In dp, at the usual size of the system's texts. */
        const val HEADER_TEXT = 16f
        const val ROW_LINE = 12f

        /** In dp at the usual size: the two lines of a row, and the most its texts grow. */
        const val ROW_LINES = 37f
        const val MOST_GROWTH = 1.2f
    }
}
