package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.core.wird.WirdTaps

/**
 * One calendar day of the wirds a widget shows. All it needs to draw the day alone, as at midnight the app is not there
 * to ask.
 *
 * @property day days since 1970-01-01, as `LocalDate.toEpochDays` counts them.
 * @property state all the wirds as one, `WirdState` in lower case: «none», «open», «rest», «paused», «done», «due»,
 * «part» or «missed».
 * @property done how many wirds are done of the [asked]; an open wird is neither.
 * @property share how much of them all was read, from 0 to 1.
 * @property finished what stands there once all of them are done: «أتممت وردك».
 * @property note what stands there while none of [rows] is of the day: «يوم راحة», «وردك متوقف».
 * @property rows every wird the reader has: first those of the day, what is still to read before what is done, then
 * those that wait for another day (state «rest»). None for a day before today, of which only the mark is shown.
 */
data class WirdCardDay(
    val day: Int,
    val state: String,
    val done: Int,
    val asked: Int,
    val share: Double,
    val finished: String,
    val note: String,
    val rows: List<WirdCardRow>,
)

/**
 * One wird of a [WirdCardDay].
 *
 * @property id names it on every day, for a widget that shows this one alone: «khatma», «reading», «tafsir» or
 * «surah:18». [WIRD_GO_LINK] before it is the link that goes on reading it.
 * @property state as [WirdCardDay.state].
 * @property value what is read, of [target]; both in pages, or in minutes where [seconds] tells them more exactly. The
 * target is 0 without an amount.
 * @property first the first page to go on with, up to [last]; 0 where the pages are not known.
 * @property whole while nothing is read: «١٥ دقيقة», «لم تُقرأ بعد»; for a wird that waits, its day: «الجمعة».
 * @property detail after the number that was read: «من ١٥ دقيقة».
 * @property finished once it is done: «تم».
 * @property tap what a button adds or marks, the name of a count of [WirdTapped]: «pages», «minutes», «tafsir» or
 * «surah.18». One page is of the khatma and of the reading at once, so all the rows of one name move together.
 * @property step how much one press adds; 1 for a surah, which is read or not.
 * @property tapped the count [tap] of this day that the record has taken in, and [tappedBack] that of what was taken
 * back. A widget that counts its own presses shows [value] and those after them, and goes on counting from there when
 * its own counts are behind, as on a phone where a backup was restored.
 * @property byHand how much of the wird was added by hand on the day, which is what a − can take back.
 * @property seconds of the mushaf read on the day, for a reading in minutes, and [pageSeconds] what one more page by
 * hand adds to them; 0 for the others.
 * @property seen of a surah, the pages the app itself saw read, which stay when its mark is taken back.
 * @property part which reminder it is of: «plans», or the number of a surah.
 * @property since the day a khatma begins on, before which no page is of it; 0 for the others.
 * @property left how many pages of the khatma are still to read, as [first] and [target] of a day to come do not know of
 * a press after them, and [end] its last page; 0 for the others.
 */
data class WirdCardRow(
    val id: String,
    val name: String,
    val state: String,
    val value: Int,
    val target: Int,
    val first: Int,
    val last: Int,
    val whole: String,
    val detail: String,
    val finished: String,
    val tap: String,
    val step: Int,
    val tapped: Int,
    val tappedBack: Int,
    val byHand: Int,
    val seconds: Int,
    val pageSeconds: Int,
    val seen: Int,
    val part: String,
    val since: Int = 0,
    val left: Int = 0,
    val end: Int = 0,
)

/**
 * What a widget that cannot reach the record counted on [day] since its first press, by name and in units: «pages»,
 * «minutes» and «tafsir», each with a «.back» for what was taken back («pages.back»), and «surah.18», which is odd when
 * the last press marked the surah as read. All of them only ever grow.
 */
data class WirdTapped(
    val day: Int,
    val counts: Map<String, Int>,
) {
    internal val taps: WirdTaps
        get() {
            fun of(name: String) = counts[name] ?: 0
            return WirdTaps(
                of(PAGES),
                of(MINUTES),
                of(TAFSIR),
                of(PAGES + BACK),
                of(MINUTES + BACK),
                of(TAFSIR + BACK),
                counts.mapNotNull { (name, count) -> surahOf(name)?.let { it to count } }.toMap(),
            )
        }
}

internal const val PAGES = "pages"
internal const val MINUTES = "minutes"
internal const val TAFSIR = "tafsir"
private const val SURAH = "surah."
private const val BACK = ".back"

internal fun surahTap(surah: Int) = "$SURAH$surah"

/** The surah of the count [tap]; `null` for another. */
internal fun surahOf(tap: String): Int? = tap.takeIf { it.startsWith(SURAH) }?.removePrefix(SURAH)?.toIntOrNull()

/** The widget «وردي». The Android app and the Swift app implement it and hand it to Koin. Called on main. */
interface WirdWidgetHost {
    /**
     * From the Saturday of this week to weeks after today, a day after the other; those to come stand as if nothing were
     * read until then. Empty without a wird.
     */
    fun showDays(days: List<WirdCardDay>)

    /** The counts of the last days, for the record to take in; none on a platform whose widget writes to the record. */
    fun tapped(): List<WirdTapped>
}

/**
 * What takes the place of a notification once it is answered, without a sound.
 *
 * @property undo what [WirdCenter.answer] needs back with [WirdAnswer.UNDO].
 */
data class WirdReply(
    val title: String,
    val body: String,
    val answers: List<WirdAnswer>,
    val day: Int,
    val undo: String,
)
