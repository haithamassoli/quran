package com.haithamassoli.aywabayan.reading

import android.content.Context
import androidx.core.content.edit
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The last days delivered to «وردي», weeks ahead, so that it turns at midnight and is redrawn after a restart without
 * the record, and the wird each placed copy shows alone, if the reader chose one for it.
 */
internal class WirdWidgetStore(
    private val context: Context,
) {
    private val saved = context.getSharedPreferences("wird_widget", Context.MODE_PRIVATE)

    /** `null` until the first delivery, which an empty list is not: the reader has no wird. */
    val days: List<WirdCardDay>?
        get() {
            val json = saved.getString(DAYS, null) ?: return null
            return wirdDaysOf(json, context.getString(R.string.widget_daily_wird))
        }

    fun save(days: List<WirdCardDay>) = saved.edit { putString(DAYS, json(days)) }

    /** The id of the wird ([WirdCardRow.id]) that the copy [widget] shows alone; `null` for those of the day. */
    fun pin(widget: Int): String? = saved.getString(PIN + widget, null)

    fun pin(
        widget: Int,
        wird: String?,
    ) = saved.edit { putString(PIN + widget, wird) }

    /** The launcher gave each of the copies [old] the id in the same place of [new], as when a phone is restored. */
    fun movePins(
        old: IntArray,
        new: IntArray,
    ) {
        val pins = old.map { pin(it) }
        saved.edit {
            old.forEach { remove(PIN + it) }
            new.zip(pins).forEach { (widget, wird) -> putString(PIN + widget, wird) }
        }
    }

    private companion object {
        const val DAYS = "days"
        const val PIN = "pin:"
    }
}

/** What the store keeps of [days]. Names apart from those of the shared code, which may change without this file. */
internal fun json(days: List<WirdCardDay>): String =
    Lenient.encodeToString(
        days.map { day ->
            SavedDay(
                day.day,
                day.state,
                day.done,
                day.asked,
                day.share,
                day.finished,
                day.note,
                day.rows.map { it.saved() },
            )
        },
    )

/**
 * The days that [json] wrote, or a version of the app before the day had rows, whose one wird is called [name] as its
 * widget was: it stands until the app delivers again, right after the update. `null` for what no version wrote.
 */
internal fun wirdDaysOf(
    json: String,
    name: String,
): List<WirdCardDay>? =
    try {
        Lenient.decodeFromString<List<SavedDay>>(json).map { it.day() }
    } catch (_: SerializationException) {
        try {
            Lenient.decodeFromString<List<OneWird>>(json).map { it.day(name) }
        } catch (_: SerializationException) {
            null
        }
    }

private val Lenient = Json { ignoreUnknownKeys = true }

@Serializable
private class SavedDay(
    val day: Int,
    val state: String,
    val done: Int,
    val asked: Int,
    val share: Double,
    val finished: String,
    val note: String,
    val rows: List<SavedRow>,
) {
    fun day() = WirdCardDay(day, state, done, asked, share, finished, note, rows.map { it.row() })
}

/** Without what only a widget that counts its own presses needs: this one writes them to the record. */
@Serializable
private class SavedRow(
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
    val byHand: Int,
) {
    fun row() =
        WirdCardRow(
            id = id,
            name = name,
            state = state,
            value = value,
            target = target,
            first = first,
            last = last,
            whole = whole,
            detail = detail,
            finished = finished,
            tap = tap,
            step = step,
            tapped = 0,
            tappedBack = 0,
            byHand = byHand,
            seconds = 0,
            pageSeconds = 0,
            seen = 0,
            part = "",
        )
}

private fun WirdCardRow.saved() =
    SavedRow(id, name, state, value, target, first, last, whole, detail, finished, tap, step, byHand)

/** A day as version 1.5.0 kept it, with one wird. [step] is 0 for a surah, which had no button. */
@Serializable
private class OneWird(
    val day: Int,
    val state: String,
    val value: Int,
    val target: Int,
    val detail: String,
    val done: String,
    val tap: String,
    val step: Int,
) {
    /** The row has no id: a tap on it opens «وردي». */
    fun day(name: String): WirdCardDay {
        val row = SavedRow("", name, state, value, target, 0, 0, detail, detail, done, tap, step, byHand = 0).row()
        return WirdCardDay(
            day = day,
            state = state,
            done = if (state == DONE) 1 else 0,
            asked = if (target > 0) 1 else 0,
            share = if (target > 0) (value / target.toDouble()).coerceAtMost(1.0) else 0.0,
            finished = done,
            note = detail,
            rows = if (state == "none" || state == REST) emptyList() else listOf(row),
        )
    }
}
