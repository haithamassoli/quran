package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a reader set as their daily portions and what they read of them: one record, from which today's portion, the
 * reminder, the widgets and every statistic are worked out. Android, iOS and the web store it as the same JSON
 * ([encodeWird]) and change it through the same commands ([WirdCommand]), so they cannot disagree.
 *
 * Days are days since 1970-01-01 in the device's own time zone, as in the record of memorization.
 *
 * The goals of each kind are versions, oldest first, and a day is judged by the one in force on it: a goal changed
 * today says nothing of the days before. Each kind has a list of its own rather than one list with a kind in it, so
 * that a kind a later version adds does not make the record unreadable to an older app.
 */
@Serializable
data class WirdRecord(
    val reading: List<WirdGoal> = emptyList(),
    val tafsir: List<WirdGoal> = emptyList(),
    /** The days of the week the khatma is read on: an amount of 0 is a day of rest, any other a day of reading. */
    val khatmaDays: List<WirdGoal> = emptyList(),
    /** The surahs read on days of the week, by number: as in [khatmaDays] an amount other than 0 is a day of it. */
    val surahs: Map<Int, List<WirdGoal>> = emptyMap(),
    /** The khatma in progress, or the finished one until another begins. */
    val khatma: WirdKhatma? = null,
    /** The finished ones before [khatma], oldest first. */
    val khatmas: List<WirdFinished> = emptyList(),
    /** The days with something read, oldest first. */
    val days: List<WirdDay> = emptyList(),
    /** Which pages the latest day of [days] is made of: the older ones keep their counts alone. */
    val now: WirdNow = WirdNow(),
    val pauses: List<WirdPause> = emptyList(),
)

@Serializable
enum class WirdKind {
    @SerialName("khatma")
    KHATMA,

    @SerialName("reading")
    READING,

    @SerialName("tafsir")
    TAFSIR,

    /** A surah on days of its own, as «الكهف» on a Friday. There can be several, so each is named by its number too. */
    @SerialName("surah")
    SURAH,
}

@Serializable
enum class WirdUnit {
    @SerialName("minutes")
    MINUTES,

    @SerialName("pages")
    PAGES,

    /** No amount: what is read is counted, and there is nothing to be short of. */
    @SerialName("open")
    OPEN,
}

/** What is asked of each day of the week from the day [from] on. */
@Serializable
data class WirdGoal(
    val from: Int,
    val unit: WirdUnit = WirdUnit.MINUTES,
    /** By weekday, Sunday first; 0 is a day of rest. */
    val amounts: List<Int> = emptyList(),
    /** The reader gave this portion up on [from]. */
    val ended: Boolean = false,
) {
    internal fun on(day: Int): Int = amounts.getOrElse(weekdayOf(day)) { 0 }
}

/** The version of a goal that [day] is judged by; `null` before the first, and once it was given up. */
internal fun List<WirdGoal>.inForce(day: Int): WirdGoal? = lastOrNull { it.from <= day }?.takeUnless { it.ended }

/** Pages [first] to [last], read in order from the day [from] on. */
@Serializable
data class WirdKhatma(
    val from: Int,
    val first: Int = 1,
    val last: Int = MUSHAF_PAGES,
    /** The day to finish by, when the reader chose one: what is missed is then spread over the days left. */
    val end: Int? = null,
    /** Pages a day, as planned at the start. */
    val rate: Int = PAGES_IN_JUZ,
    /** Quarters of a hizb a day ([Quarters]), when it is planned in them; [rate] is then about as many pages. */
    val quarters: Int? = null,
    @Serializable(PagesSerializer::class)
    val read: Set<Int> = emptySet(),
    /** The day its last page was read. */
    val finished: Int? = null,
) {
    val pages: Int get() = last - first + 1
    val left: Int get() = pages - read.size

    /** Where to go on from. */
    val next: Int get() = (first..last).firstOrNull { it !in read } ?: last
}

@Serializable
data class WirdFinished(
    val from: Int,
    val day: Int,
    val pages: Int,
)

/** What was read on one [day]. What the app measured and what the reader added by hand are kept apart. */
@Serializable
data class WirdDay(
    val day: Int,
    /** Seconds with the mushaf open. */
    val seconds: Int = 0,
    /** Seconds with the tafsir open. */
    val tafsir: Int = 0,
    /** Different pages read in the app. */
    val pages: Int = 0,
    val handPages: Int = 0,
    val handMinutes: Int = 0,
    val handTafsir: Int = 0,
    /** Seconds a page of [handPages] is taken to be, as the reader's pace was that day. */
    val pace: Int = 0,
    /** Pages that were new to the khatma. */
    val khatma: Int = 0,
    /** The pages of the khatma among [handPages] that no reading in the app has confirmed: undoing takes these back. */
    @Serializable(PagesSerializer::class)
    val hand: Set<Int> = emptySet(),
    /** What the khatma asked of the day. */
    val asked: Int = 0,
    /** The surahs read whole in the app, kept for the days after, which only know how many pages were read. */
    @Serializable(PagesSerializer::class)
    val surahs: Set<Int> = emptySet(),
    /** Those the reader marked as read elsewhere. A mark and no more: it adds neither pages nor time to the day. */
    @Serializable(PagesSerializer::class)
    val handSurahs: Set<Int> = emptySet(),
    /** What the widget counted and this record already has. */
    val taps: WirdTaps = WirdTaps(),
) {
    val readSeconds: Int get() = seconds + handMinutes * SECONDS_IN_MINUTE + handPages * pace
    val tafsirSeconds: Int get() = tafsir + handTafsir * SECONDS_IN_MINUTE
    val allPages: Int get() = pages + handPages
}

/**
 * What a widget that cannot reach the record counted on a day, from its first tap on. Every count only ever grows, what
 * was taken back too, so that a tap made while the app reads them is never lost and none is taken in twice.
 */
@Serializable
data class WirdTaps(
    val pages: Int = 0,
    val minutes: Int = 0,
    val tafsir: Int = 0,
    val pagesBack: Int = 0,
    val minutesBack: Int = 0,
    val tafsirBack: Int = 0,
    /** By the number of a surah: odd when the last tap marked it as read, even when it took the mark back. */
    val surahs: Map<Int, Int> = emptyMap(),
)

/**
 * What an erased record leaves of the daily portions: what the widget counted and the record already took in. The widget
 * goes on from its own totals, and without this they would be added to the days once more.
 */
fun WirdRecord.erased(): WirdRecord =
    WirdRecord(days = days.filter { it.taps != WirdTaps() }.map { WirdDay(it.day, taps = it.taps) })

@Serializable
data class WirdNow(
    /** The pages read in the app. */
    @Serializable(PagesSerializer::class)
    val seen: Set<Int> = emptySet(),
    /** Those of them the khatma has not come to yet: they are of it once it does. */
    @Serializable(PagesSerializer::class)
    val ahead: Set<Int> = emptySet(),
    /** The pages of the day that were new to the khatma, those marked by hand too: [WirdDay.khatma] is how many. */
    @Serializable(PagesSerializer::class)
    val khatma: Set<Int> = emptySet(),
) {
    /** Those of [day], the latest one: what it was marked by hand is known as well from before the app kept the others. */
    internal fun taken(day: WirdDay): Set<Int> = khatma + day.hand
}

/** No portion from the day [from] until the day [until], or until the reader comes back when that is `null`. */
@Serializable
data class WirdPause(
    val from: Int,
    val until: Int? = null,
) {
    internal operator fun contains(day: Int) = day >= from && (until == null || day < until)
}

const val MUSHAF_PAGES = 604
internal const val PAGES_IN_JUZ = 20
internal const val SECONDS_IN_MINUTE = 60
