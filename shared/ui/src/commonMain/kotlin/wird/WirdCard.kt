package com.haithamassoli.aywabayan.ui.wird

/**
 * One calendar day of the wird a widget shows: the khatma when there is one, else the reading, else the
 * tafsir, else the surah of the day. All it
 * needs to draw the day alone, as at midnight the app is not there to ask.
 *
 * @property day days since 1970-01-01, as `LocalDate.toEpochDays` counts them.
 * @property state `WirdState` in lower case: «none», «open», «rest», «paused», «done», «due», «part» or «missed».
 * @property value what is read, of [target]; both in pages or minutes as [tap] says. The target is 0 without an amount.
 * @property detail under the number while it is not done: «من ١٥ دقيقة», «يوم راحة».
 * @property done what stands there once the taps of the widget complete it: «أتممت وردك».
 * @property tap what the + adds: «pages», «minutes» or «tafsir». «surah» for one, which is read or not and has no +.
 * @property step how much of it one tap adds.
 * @property tapped the taps of this day, in units of [tap], that [value] already includes. A widget that counts its own
 * taps shows [value] and those after it.
 * @property alone nothing but this wird is still to be read that day of those reminded of together, which the surahs are
 * not: once it is done, that reminder has nothing to ask for.
 */
data class WirdCardDay(
    val day: Int,
    val state: String,
    val value: Int,
    val target: Int,
    val detail: String,
    val done: String,
    val tap: String,
    val step: Int,
    val tapped: Int,
    val alone: Boolean = true,
)

/** What a widget that cannot reach the record counted on [day] since its first tap, in units and not in taps. */
data class WirdTapped(
    val day: Int,
    val pages: Int,
    val minutes: Int,
    val tafsir: Int,
)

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

/** An answer a notification offers. [id] is what the platform hands back to [WirdCenter.answer]. */
enum class WirdAnswer(
    val id: String,
) {
    /** «قرأت من مصحفي»: the rest of the day's portion was read from a printed mushaf. */
    READ("wird.read"),

    /** «إيقاف مؤقت», for three days. */
    PAUSE("wird.pause"),

    /** «أسبوع», after a pause. */
    WEEK("wird.week"),

    /** «تراجع», after any of them. */
    UNDO("wird.undo"),
    ;

    companion object {
        fun of(id: String): WirdAnswer? = entries.firstOrNull { it.id == id }
    }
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
