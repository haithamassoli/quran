package com.haithamassoli.aywabayan.reading

import com.haithamassoli.aywabayan.widgets.LOW
import com.haithamassoli.aywabayan.widgets.TINY
import kotlin.math.max
import kotlin.math.min

/**
 * How «وردي» lists the wirds of a day: [lines] of [columns] each, as many as the size holds and the day has.
 *
 * How many are done stands over them, or in a ring [side] dp across beside them where the widget is too low for both:
 * one cell high, as every widget is on a phone held sideways. The wirds come before all else, so the days of the
 * [week] and the [note] under the rows only take what they leave.
 *
 * @property side 0 without the ring.
 * @property cellWidth the room of one wird, in dp, as [cellHeight] is.
 * @property spare what the rows leave under them, in dp: a few wirds do not fill a high widget. The [link] to the ready
 * wirds stands in it where it has the height of a button.
 */
internal data class WirdGrid(
    val lines: Int,
    val columns: Int,
    val headed: Boolean,
    val side: Int,
    val week: Boolean,
    val note: Boolean,
    val cellWidth: Int,
    val cellHeight: Int,
    val spare: Int,
) {
    val shown: Int get() = lines * columns
    val link: Boolean get() = spare >= BUTTON
}

/**
 * [width] and [height] are the widget's, in dp. A larger [fontScale] of the system needs higher rows. [waiting] says
 * whether a wird waits for another day, which the note names when none of today's is left out.
 */
internal fun wirdGrid(
    wirds: Int,
    width: Int,
    height: Int,
    fontScale: Float = 1f,
    waiting: Boolean = false,
): WirdGrid {
    val scale = fontScale.coerceIn(1f, MOST_SCALE)
    val least = (LEAST_ROW * scale).toInt()
    val across = width - PADDING
    val inner = height - if (height < TINY) TIGHT_PADDING else PADDING
    val under = inner - (HEADER * scale).toInt()
    if (height < LOW || under < 2 * least) return low(wirds, across, inner, least, scale)

    val fit = under / least
    val columns = columns(wirds, fit, most = (across / (WIDE_CELL * scale)).toInt().coerceIn(1, 2))
    val lines = min(fit, linesOf(wirds, columns))
    var left = under - lines * least
    val week = left >= WEEK
    if (week) left -= WEEK
    val footer = (FOOTER * scale).toInt()
    val note = left >= footer && (waiting || wirds > lines * columns)
    if (note) left -= footer
    // Before the rows grow into what is left, but not where that would leave them as low as they can be.
    val link = left >= BUTTON + lines * EASE
    if (link) left -= BUTTON
    val cell = min(least + left / lines, HIGHEST_ROW)
    return WirdGrid(
        lines = lines,
        columns = columns,
        headed = true,
        side = 0,
        week = week,
        note = note,
        cellWidth = across / columns,
        cellHeight = cell,
        spare = (lines * least + left - lines * cell).coerceAtLeast(0) + if (link) BUTTON else 0,
    )
}

private fun low(
    wirds: Int,
    across: Int,
    inner: Int,
    least: Int,
    scale: Float,
): WirdGrid {
    val side = min(min(inner, LOW_RING), across * 3 / 10)
    val room = across - side - RING_GAP
    val fit = max(1, inner / least)
    val columns = columns(wirds, fit, most = (room / (NARROW_CELL * scale)).toInt().coerceIn(1, MOST_COLUMNS))
    val lines = min(fit, linesOf(wirds, columns))
    return WirdGrid(
        lines = lines,
        columns = columns,
        headed = false,
        side = side,
        week = false,
        note = false,
        cellWidth = room / columns,
        cellHeight = inner / lines,
        spare = 0,
    )
}

/** The fewest that show all the wirds in the lines that [fit], or [most]: beside each other their texts are shorter. */
private fun columns(
    wirds: Int,
    fit: Int,
    most: Int,
): Int = linesOf(wirds, fit).coerceIn(1, most)

private fun linesOf(
    wirds: Int,
    columns: Int,
): Int = (wirds + columns - 1) / columns

/** In dp: the padding of the panel, and what is left of it in a widget below [TINY]. */
private const val PADDING = 16
private const val TIGHT_PADDING = 8

/** In dp, their gaps included: the header of `widget_daily_wird_list`, its week, and its note. */
private const val HEADER = 24
private const val WEEK = 56
private const val FOOTER = 20

/** In dp, the gap included: a row that holds two lines of text and still answers to a finger, and the highest. */
private const val LEAST_ROW = 44
private const val HIGHEST_ROW = 96

/** In dp: what a row has over the least before the ready wirds take their place under them. */
private const val EASE = 12

/** Beyond it the texts keep the size their row has room for (WirdListViews), rather than leave one row alone. */
private const val MOST_SCALE = 1.3f

/** In dp: what a wird takes beside another one, over and beside which there is a header or a ring. */
private const val WIDE_CELL = 220
private const val NARROW_CELL = 150
private const val MOST_COLUMNS = 3

/** The ring of `widget_daily_wird_list_low`, in dp, and the gap beside it. */
private const val LOW_RING = 76
private const val RING_GAP = 6
