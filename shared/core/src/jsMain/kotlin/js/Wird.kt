@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDoing
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaView
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdOn
import com.haithamassoli.aywabayan.core.wird.WirdProgress
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdSpan
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.WirdWeek
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.decodeWird
import com.haithamassoli.aywabayan.core.wird.encodeWird
import com.haithamassoli.aywabayan.core.wird.khatmaView
import com.haithamassoli.aywabayan.core.wird.pace
import com.haithamassoli.aywabayan.core.wird.toComplete
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.core.wird.wirdProgress
import com.haithamassoli.aywabayan.core.wird.wirdWeek
import kotlinx.serialization.json.Json
import com.haithamassoli.aywabayan.core.wird.WirdClock as Clock
import com.haithamassoli.aywabayan.core.wird.nextRamadan as ramadan

// As with the record of memorization, what crosses is JSON with every field written.
private val json =
    Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

/** The record of the daily portions, in memory between calls. Days are days since 1970-01-01, local. */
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

    /** The day to ask about when the calendar says [today]: a day lived twice on a trip is the later one. */
    fun today(today: Int): Int = record.today(today)

    /** A `WirdOn`. */
    fun on(
        day: Int,
        today: Int,
    ): String = json.encodeToString(WirdOn.serializer(), wirdOn(record, day, today))

    /** A `WirdProgress`; [kind] is a `WirdKind` and [span] a `WirdSpan`. */
    fun progress(
        kind: String,
        span: String,
        ago: Int,
        today: Int,
    ): String {
        val progress =
            wirdProgress(record, WirdKind.valueOf(kind.uppercase()), WirdSpan.valueOf(span.uppercase()), ago, today)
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
