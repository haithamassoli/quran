package com.haithamassoli.aywabayan.core.wird

/** What is on the screen, for [WirdClock]. */
enum class WirdDoing {
    MUSHAF,
    TAFSIR,
}

/**
 * Counts the time and the pages of a reading while it goes on.
 *
 * It is told what the screen shows ([show]), that the reader touched it or turned a page ([touch]), and from time to
 * time what has been counted is taken out of it ([take]) and written down. Times are milliseconds of a clock that only
 * runs forwards; the calendar names the day and nothing else, so changing the device's time adds no reading.
 *
 * Reading leaves no trace but a page turned every few minutes, so the clock goes on for a while after the last sign of a
 * reader and then stops until the next one: twice what they take for the pages in view, within [IDLE] and [LONG_IDLE].
 * A page that scrolls by itself is no such sign, or a phone left scrolling overnight would have read a juz; but who
 * reads it so touches nothing for long, and is waited for longest.
 */
class WirdClock {
    private var doing: WirdDoing? = null
    private var pages: List<Int> = emptyList()
    private var last = 0L
    private var seen = 0L
    private var idle = IDLE
    private var pace = 0
    private var day = 0

    private var mushaf = 0L
    private var tafsir = 0L
    private val dwell = mutableMapOf<Int, Long>()
    private val fresh = mutableListOf<Int>()

    /** Seconds on a page before it is read. The reader's pace shortens it for one who reviews fast ([needed]). */
    var needed: Int = LONGEST_NEED
        private set

    fun paced(secondsPerPage: Int) {
        pace = secondsPerPage
        needed = (secondsPerPage * SHARE_OF_PACE).toInt().coerceIn(SHORTEST_NEED, LONGEST_NEED)
    }

    /**
     * The screen shows [doing] with [pages] in view, or nothing that counts when it is `null`. [byReader] is false for
     * pages the screen turns by itself, scrolling.
     */
    fun show(
        doing: WirdDoing?,
        pages: List<Int>,
        now: Long,
        byReader: Boolean = true,
    ) {
        advance(now)
        // Coming to the page, and turning it, are signs of a reader too.
        val turned = byReader && pages != this.pages
        if (doing != null && (doing != this.doing || turned)) seen = now
        idle = if (byReader) (2 * pace * pages.size * MILLIS).coerceIn(IDLE, LONG_IDLE) else LONG_IDLE
        this.doing = doing
        this.pages = pages
    }

    fun touch(now: Long) {
        advance(now)
        seen = now
    }

    /** What was counted since the last time, on the day [day] is or was; `null` when that is nothing worth writing. */
    fun take(
        now: Long,
        today: Int,
    ): WirdCommand.Read? {
        advance(now)
        val on = if (day == 0) today else day
        val seconds = (mushaf / MILLIS).toInt()
        val studied = (tafsir / MILLIS).toInt()
        val read = WirdCommand.Read(on, seconds, studied, fresh.toList())
        if (today != on) {
            dwell.clear()
            mushaf = 0
            tafsir = 0
        } else {
            mushaf -= seconds * MILLIS
            tafsir -= studied * MILLIS
        }
        // With nothing on the screen the reading is over, and the next one is of the day it is written on.
        day = if (doing == null) 0 else today
        // A page read is told once, and again only when it is read again: that may be on another day.
        if (doing == null) dwell.entries.removeAll { it.value >= needed * MILLIS }
        fresh.clear()
        return read.takeIf { it.seconds > 0 || it.tafsir > 0 || it.pages.isNotEmpty() }
    }

    /** Seconds counted and not taken yet, for a number on the screen that moves between two writes. */
    fun waiting(now: Long): Int {
        advance(now)
        return (mushaf / MILLIS).toInt()
    }

    private fun advance(now: Long) {
        val from = last
        last = maxOf(last, now)
        val spent = minOf(now, seen + idle) - from
        // The driver asks every few seconds. A longer gap is a device that slept with the page open.
        if (spent <= 0 || now - from > LONGEST_GAP) return
        when (doing) {
            WirdDoing.MUSHAF -> {
                mushaf += spent
                for (page in pages) {
                    val before = dwell[page] ?: 0
                    val after = before + spent / pages.size
                    dwell[page] = after
                    if (before < needed * MILLIS && after >= needed * MILLIS) fresh += page
                }
            }

            WirdDoing.TAFSIR -> {
                tafsir += spent
            }

            null -> {}
        }
    }

    private companion object {
        const val MILLIS = 1000L
        const val IDLE = 5 * 60 * MILLIS
        const val LONG_IDLE = 20 * 60 * MILLIS
        const val LONGEST_GAP = 90 * MILLIS
        const val LONGEST_NEED = 20
        const val SHORTEST_NEED = 8
        const val SHARE_OF_PACE = 0.5
    }
}
