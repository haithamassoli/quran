@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.reminders.WirdAsk
import com.haithamassoli.aywabayan.core.reminders.quietUntil
import com.haithamassoli.aywabayan.core.reminders.wirdAsks
import com.haithamassoli.aywabayan.core.wird.WirdAgenda
import com.haithamassoli.aywabayan.core.wird.WirdAhead
import com.haithamassoli.aywabayan.core.wird.WirdBoard
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDoing
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaView
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdLate
import com.haithamassoli.aywabayan.core.wird.WirdNext
import com.haithamassoli.aywabayan.core.wird.WirdOffer
import com.haithamassoli.aywabayan.core.wird.WirdOn
import com.haithamassoli.aywabayan.core.wird.WirdOutlook
import com.haithamassoli.aywabayan.core.wird.WirdProgress
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdSpan
import com.haithamassoli.aywabayan.core.wird.WirdStop
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.WirdWeek
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.decodeWird
import com.haithamassoli.aywabayan.core.wird.encodeWird
import com.haithamassoli.aywabayan.core.wird.firstDay
import com.haithamassoli.aywabayan.core.wird.khatmaAhead
import com.haithamassoli.aywabayan.core.wird.khatmaLate
import com.haithamassoli.aywabayan.core.wird.khatmaView
import com.haithamassoli.aywabayan.core.wird.khatmasDone
import com.haithamassoli.aywabayan.core.wird.nextSurah
import com.haithamassoli.aywabayan.core.wird.offers
import com.haithamassoli.aywabayan.core.wird.pace
import com.haithamassoli.aywabayan.core.wird.prayerPages
import com.haithamassoli.aywabayan.core.wird.surahPage
import com.haithamassoli.aywabayan.core.wird.toComplete
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.wirdAgenda
import com.haithamassoli.aywabayan.core.wird.wirdBoard
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.core.wird.wirdOutlook
import com.haithamassoli.aywabayan.core.wird.wirdPrayers
import com.haithamassoli.aywabayan.core.wird.wirdProgress
import com.haithamassoli.aywabayan.core.wird.wirdWeek
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import com.haithamassoli.aywabayan.core.wird.WirdClock as Clock
import com.haithamassoli.aywabayan.core.wird.nextRamadan as ramadan

/**
 * The record of the daily portions, in memory between calls. Days are days since 1970-01-01, local.
 *
 * TooManyFunctions is suppressed, as on [HifzBook]: what is asked of the record is a method of what holds it.
 */
@Suppress("TooManyFunctions")
@JsExport
class WirdBook internal constructor(
    internal val record: WirdRecord,
) {
    /** The text to store. */
    fun stored(): String = encodeWird(record)

    /** After a `WirdCommand`, as JSON with its `type`. */
    fun after(
        command: String,
        today: Int,
    ): WirdBook = WirdBook(record.after(json.decodeFromString(WirdCommand.serializer(), command), today))

    /** Whether there is a wird or a reading to look back at, the wird of it given up or not. */
    fun begun(): Boolean = record.firstDay() != null

    /** The day to ask about when the calendar says [today]: a day lived twice on a trip is the later one. */
    fun today(today: Int): Int = record.today(today)

    /** A `WirdOn`. */
    fun on(
        day: Int,
        today: Int,
    ): String = json.encodeToString(WirdOn.serializer(), wirdOn(record, day, today))

    /** A `WirdAgenda`: all the wirds of [day], and those that wait for another. */
    fun agenda(
        day: Int,
        today: Int,
    ): String = json.encodeToString(WirdAgenda.serializer(), wirdAgenda(record, day, today))

    /** A `WirdBoard`: every wird over a `WirdSpan`. */
    fun board(
        span: String,
        ago: Int,
        today: Int,
    ): String {
        val board = wirdBoard(record, WirdSpan.valueOf(span.uppercase()), ago, today)
        return json.encodeToString(WirdBoard.serializer(), board)
    }

    /** `WirdStop[]`: today over the prayers. [surahs] is JSON, the prayer (0 to 4) chosen for a surah by its number. */
    fun prayers(
        today: Int,
        surahs: String,
    ): String {
        val chosen = json.decodeFromString(MapSerializer(Int.serializer(), Int.serializer()), surahs)
        return json.encodeToString(ListSerializer(WirdStop.serializer()), wirdPrayers(record, today, chosen))
    }

    /** A `WirdProgress`; [kind] is a `WirdKind`, [span] a `WirdSpan` and [surah] the number of one for `surah`. */
    fun progress(
        kind: String,
        span: String,
        ago: Int,
        today: Int,
        surah: Int?,
    ): String {
        val of = WirdKind.valueOf(kind.uppercase())
        val progress = wirdProgress(record, of, WirdSpan.valueOf(span.uppercase()), ago, today, surah)
        return json.encodeToString(WirdProgress.serializer(), progress)
    }

    /** A `WirdKhatmaView`, or `null` without a khatma. */
    fun khatma(today: Int): String? =
        khatmaView(record, today)?.let { json.encodeToString(WirdKhatmaView.serializer(), it) }

    /** The `WirdCommand` that adds by hand all the mushaf's wirds still lack on [day], or `null` when they lack nothing. */
    fun toComplete(day: Int): String? =
        record.toComplete(day)?.let { json.encodeToString(WirdCommand.serializer(), it) }

    /** What a goal comes to: a `WirdWeek`. */
    fun week(
        unit: String,
        amounts: Array<Int>,
        today: Int,
    ): String {
        val week = wirdWeek(record, WirdUnit.valueOf(unit.uppercase()), amounts.toList(), today)
        return json.encodeToString(WirdWeek.serializer(), week)
    }

    /**
     * `WirdAsk[]`: what [local], the day of the calendar, and the [days] after it are to be reminded of. The part of an
     * ask is that of a `WirdAlert`.
     */
    fun asks(
        local: Int,
        days: Int,
    ): String = json.encodeToString(ListSerializer(WirdAsk.serializer()), wirdAsks(record, local, days))

    /** The `quietUntil` of the settings of the reminders, or `null` when nothing is paused on [day]. */
    fun quietUntil(day: Int): Int? = record.quietUntil(day)

    /** Seconds the reader takes for a page. */
    fun pace(today: Int): Int = record.pace(today)

    /** The `WirdRecord` with every field. */
    fun record(): String = json.encodeToString(WirdRecord.serializer(), record)
}

/** The record stored as [text], or `null` when it is no record; keep the text aside then. */
@JsExport
fun readWird(text: String): WirdBook? = decodeWird(text)?.let(::WirdBook)

@JsExport
fun emptyWird(): WirdBook = WirdBook(WirdRecord())

/** The first and the twenty-ninth day of the next Ramadan, or of this one. */
@JsExport
fun nextRamadan(today: Int): Array<Int> = ramadan(today).let { arrayOf(it.first, it.last) }

/** The `WirdOffer`s of the day: the wirds to begin with one choice. */
@JsExport
fun wirdOffers(
    book: WirdBook,
    today: Int,
): String = json.encodeToString(ListSerializer(WirdOffer.serializer()), book.record.offers(today))

/** What a `WirdCommand` would come to: a `WirdOutlook`, or `null` when it sets no wird. */
@JsExport
fun wirdOutlookOf(
    book: WirdBook,
    command: String,
    today: Int,
): String? =
    wirdOutlook(book.record, json.decodeFromString(WirdCommand.serializer(), command), today)
        ?.let { json.encodeToString(WirdOutlook.serializer(), it) }

/** `WirdAhead[]`: the first days of the khatma once a `WirdCommand` was sent. */
@JsExport
fun wirdAheadOf(
    book: WirdBook,
    command: String,
    today: Int,
    count: Int,
): String {
    val then = book.record.after(json.decodeFromString(WirdCommand.serializer(), command), today)
    return json.encodeToString(ListSerializer(WirdAhead.serializer()), khatmaAhead(then, today, count))
}

/** A `WirdLate`, or `null` while the khatma can be finished by its day. */
@JsExport
fun wirdLateOf(
    book: WirdBook,
    today: Int,
): String? = khatmaLate(book.record, today)?.let { json.encodeToString(WirdLate.serializer(), it) }

/** The next day with a surah of its own: a `WirdNext`, or `null` without one. */
@JsExport
fun nextWirdSurah(
    book: WirdBook,
    today: Int,
): String? = book.record.nextSurah(today)?.let { json.encodeToString(WirdNext.serializer(), it) }

/** The page to go on with [surah] from. */
@JsExport
fun wirdSurahPage(
    book: WirdBook,
    surah: Int,
    today: Int,
): Int = book.record.surahPage(surah, today)

/** How many khatmas of the whole mushaf were finished. */
@JsExport
fun wirdKhatmasDone(book: WirdBook): Int = book.record.khatmasDone

/** So many pages of a day over the five prayers, or `null` when there are fewer pages than prayers. */
@JsExport
fun wirdPrayerPages(target: Int): Int? = prayerPages(target)

/** Counts the time and the pages of a reading. Times are milliseconds of a clock that only runs forwards. */
@JsExport
class WirdClock {
    private val clock = Clock()

    fun paced(secondsPerPage: Int) = clock.paced(secondsPerPage)

    /**
     * [doing] is `mushaf`, `tafsir`, or `null` when nothing that counts is on the screen; [byReader] is false for pages
     * the screen turned by itself (the automatic scroll, the voice).
     */
    fun show(
        doing: String?,
        pages: Array<Int>,
        now: Double,
        byReader: Boolean,
    ) = clock.show(doing?.let { WirdDoing.valueOf(it.uppercase()) }, pages.toList(), now.toLong(), byReader)

    fun touch(now: Double) = clock.touch(now.toLong())

    /** The `WirdCommand` with what was counted since the last time, or `null` when that is nothing. */
    fun take(
        now: Double,
        today: Int,
    ): String? = clock.take(now.toLong(), today)?.let { json.encodeToString(WirdCommand.serializer(), it) }

    /** Seconds of the mushaf counted and not taken yet. */
    fun waiting(now: Double): Int = clock.waiting(now.toLong())
}
