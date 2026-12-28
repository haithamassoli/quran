package com.haithamassoli.aywabayan.ui.reader

import kotlin.math.roundToInt

/**
 * Keeps the line at the top of the window where it was in its page as another width of the window makes the pages of
 * the vertical mushaf taller or lower: the same offset in pixels would be another line, or lie past the end of the page.
 *
 * @param height of the pages the offset the reader opened at was counted in, 0 where nobody knows.
 */
internal class PlaceInPage(
    height: Int = 0,
) {
    var height = height
        private set

    // The last place this asked for. While the reader has not moved on from it, its share of the page is counted from
    // where they were: a window resized with a finger would otherwise lose a part of a pixel on every frame.
    private var asked: Pair<Int, Int>? = null
    private var share = 0f

    /**
     * The pages are now [newHeight] tall, with the top of the window [offset] below the start of page [index].
     *
     * @return the offset of the same line, `null` where it stays.
     */
    fun resized(
        index: Int,
        offset: Int,
        newHeight: Int,
    ): Int? {
        val before = height
        height = newHeight
        if (before == newHeight || before == 0) return null
        if (asked != index to offset) share = offset.toFloat() / before
        return (share * newHeight).roundToInt().also { asked = index to it }
    }
}
