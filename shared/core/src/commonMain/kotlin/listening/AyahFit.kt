package com.haithamassoli.aywabayan.core.listening

import kotlin.math.ceil
import kotlin.math.floor

/** The height of a line of the ayah, in its text size: room for the marks above and below the letters. */
const val AYAH_LINE_HEIGHT: Double = 1.9

/** How the listening screen writes an ayah, in the unit of the room it was fitted in (dp, or CSS pixels). */
class AyahFit(
    /** The text size. */
    val size: Double,
    /** The width to break the lines at: the narrowest that adds none, so that no line is left with one word. */
    val width: Double,
    val lines: Int,
    /** Whether the ayahs before and after it have room around it. */
    val neighbours: Boolean = false,
)

/**
 * The text size of the ayah in listening mode: the largest its room can hold. The number of its letters says little
 * about that, as the marks count among them and the same ayah is one line on a tablet and five on a phone.
 *
 * Every width is measured once, at one size, and the lines are counted from there. Laying the text out at each size
 * tried would shape it a dozen times just as the next ayah slides in.
 *
 * @param widths the width of each word at a text size of 1; the ayah's number is part of the last one.
 * @param gap the width of a space at that size.
 */
class AyahWords(
    private val widths: DoubleArray,
    private val gap: Double,
) {
    private val widest = widths.maxOrNull() ?: 0.0

    /**
     * On its stage between the header and the controls, [width] × [height] without its margins. A longer ayah than
     * the stage holds at the smallest size scrolls. [scale] is the reader's own text size, 1 by default.
     */
    fun onStage(
        width: Double,
        height: Double,
        scale: Double = 1.0,
    ): AyahFit {
        val largest = maxOf(LARGEST * scale, minOf(width, height) * STAGE_SHARE)
        val around = height - 2 * NEIGHBOUR_HEIGHT
        if (height >= NEIGHBOURS_FROM) {
            val fit = fit(width, around, SMALLEST * scale, largest)
            if (fit.size >= COMFORTABLE * scale) return AyahFit(fit.size, fit.width, fit.lines, neighbours = true)
        }
        return fit(width, height, SMALLEST * scale, largest)
    }

    /**
     * Alone on a screen of [width] × [height], read from further away. Margins are kept while the text stays
     * comfortable within them; a very long ayah takes them too, since scrolling would bring the controls back.
     */
    fun atRest(
        width: Double,
        height: Double,
        scale: Double = 1.0,
    ): AyahFit {
        val side = minOf(width, height)
        val largest = maxOf(LARGEST * scale, minOf(side * REST_SHARE, REST_LARGEST))
        val room = (height - 2 * captionRoom(width, height, scale)).coerceAtLeast(0.0)
        val comfortable = COMFORTABLE * scale
        val airy = fit(width * REST_WIDTH, minOf(height * REST_HEIGHT, room), comfortable, largest)
        val holds = height(airy.lines, airy.size) <= minOf(height * REST_HEIGHT, room)
        if (holds && airy.size >= comfortable) return airy
        return fit(width - 2 * AYAH_MARGIN, room, REST_SMALLEST * scale, comfortable)
    }

    /**
     * The largest size from [smallest] to [largest] at which the lines fit; [smallest] when none does. Only a word
     * wider than the line at [smallest] makes it smaller still: a word of the Quran is never broken.
     */
    private fun fit(
        width: Double,
        height: Double,
        smallest: Double,
        largest: Double,
    ): AyahFit {
        // At least 1, for a stage that has no width yet while the window is laid out.
        val line = width / SLACK
        val unbroken = if (widest > 0) (line / widest).coerceAtLeast(1.0) else largest
        val least = minOf(smallest, unbroken)
        var high = minOf(largest, unbroken)
        var low = least
        if (!fits(high, line, height)) {
            while (high - low > STEP) {
                val middle = (low + high) / 2
                if (fits(middle, line, height)) low = middle else high = middle
            }
            high = low
        }
        // Whole halves, so that a window dragged wider does not change the size at every pixel.
        val size = maxOf(least, floor(high * 2) / 2)
        val lines = lines(size, line)
        return AyahFit(size, ceil(balanced(size, line, lines) * SLACK).coerceAtMost(width), lines)
    }

    private fun fits(
        size: Double,
        width: Double,
        height: Double,
    ) = height(lines(size, width), size) <= height

    /** A line is laid out in whole pixels, so it may take up to one more than its height. */
    private fun height(
        lines: Int,
        size: Double,
    ) = lines * (size * AYAH_LINE_HEIGHT + 1)

    /** How many lines the words take when each line is filled before the next one starts, as text is laid out. */
    private fun lines(
        size: Double,
        width: Double,
    ): Int {
        var lines = 1
        var used = 0.0
        for (word in widths) {
            val after = if (used == 0.0) word else used + gap + word
            if (used > 0 && after * size > width) {
                lines++
                used = word
            } else {
                used = after
            }
        }
        return lines
    }

    /** The narrowest width that takes no more than [lines]. */
    private fun balanced(
        size: Double,
        width: Double,
        lines: Int,
    ): Double {
        var low = 0.0
        var high = width
        while (high - low > 1) {
            val middle = (low + high) / 2
            if (middle >= widest * size && lines(size, middle) <= lines) high = middle else low = middle
        }
        return high
    }

    companion object {
        /** Kept clear on each side of the ayah on its stage. */
        const val AYAH_MARGIN: Double = 22.0

        /** The height of each of the two lines that show the ayahs around it. */
        const val NEIGHBOUR_HEIGHT: Double = 56.0

        /** The text size of the line that names the surah and the ayah at rest. */
        fun captionSize(
            width: Double,
            height: Double,
            scale: Double = 1.0,
        ): Double = (minOf(width, height) * CAPTION_SHARE).coerceIn(CAPTION_SMALLEST, CAPTION_LARGEST) * scale

        /** What the caption keeps clear at the bottom, and the ayah at the top too, to stay in the middle. */
        fun captionRoom(
            width: Double,
            height: Double,
            scale: Double = 1.0,
        ): Double = captionSize(width, height, scale) * CAPTION_LINES

        private const val SMALLEST = 24.0
        private const val COMFORTABLE = 28.0
        private const val LARGEST = 35.0
        private const val STAGE_SHARE = 0.075
        private const val NEIGHBOURS_FROM = 292.0

        private const val REST_SMALLEST = 18.0
        private const val REST_LARGEST = 120.0
        private const val REST_SHARE = 0.12
        private const val REST_WIDTH = 0.86
        private const val REST_HEIGHT = 0.7

        private const val CAPTION_SHARE = 0.03
        private const val CAPTION_SMALLEST = 15.0
        private const val CAPTION_LARGEST = 30.0
        private const val CAPTION_LINES = 2.6

        private const val STEP = 0.25

        /**
         * The lines are counted in a little less than the width they get: the text is laid out in whole pixels, and a
         * word must not fall to a line of its own for one.
         */
        private const val SLACK = 1.01
    }
}
