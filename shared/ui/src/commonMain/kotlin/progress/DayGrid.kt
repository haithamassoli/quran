package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.ui.geometry.Offset
import com.haithamassoli.aywabayan.ui.wird.DAYS_IN_WEEK

/**
 * Where the map of days draws each of its [count] days, in pixels: a column a week from Saturday down, right to left,
 * so the newest week is at the left edge. The apps are laid out right to left only, so there is no other way around.
 *
 * @param head the height over the days, for the names of the months.
 * @param edge what the outline of a day at the edge of the map needs beside it.
 */
internal data class DayGrid(
    val count: Int,
    val cell: Float,
    val gap: Float,
    val head: Float,
    val edge: Float,
) {
    private val step = cell + gap
    private val weeks = (count + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK
    val width = 2 * edge + weeks * step - gap
    val height = head + DAYS_IN_WEEK * step - gap + edge

    /** The top left corner of the day [index]. */
    fun corner(index: Int) = Offset(columnEnd(index) - cell, top(index % DAYS_IN_WEEK))

    /** The right side of the column [index] is in, where the name of a month begins. */
    fun columnEnd(index: Int) = width - edge - index / DAYS_IN_WEEK * step

    /** The top of the row of a weekday, from Saturday. */
    fun top(row: Int) = head + row * step

    /** The day nearest to a press: the days are smaller than a finger, and none lies between two of them. */
    fun nearest(at: Offset): Int {
        val week = ((width - edge + gap / 2 - at.x) / step).toInt().coerceIn(0, weeks - 1)
        val row = ((at.y - head + gap / 2) / step).toInt().coerceIn(0, DAYS_IN_WEEK - 1)
        return (week * DAYS_IN_WEEK + row).coerceAtMost(count - 1)
    }
}
