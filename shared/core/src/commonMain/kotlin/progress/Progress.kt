package com.haithamassoli.aywabayan.core.progress

import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.KEPT_DAYS
import com.haithamassoli.aywabayan.core.wird.DAYS_IN_WEEK
import com.haithamassoli.aywabayan.core.wird.SECONDS_IN_MINUTE
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdSpan
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.firstDay
import com.haithamassoli.aywabayan.core.wird.periodOf
import com.haithamassoli.aywabayan.core.wird.wirdOn
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/*
 * «تقدّمي», which puts «وردي» and «حفظي» together. Worked out from their two records: nothing of it is stored, so there
 * is nothing to sync, to carry in a backup or to fall out of step with them.
 */

@Serializable
enum class ProgressSpan {
    @SerialName("week")
    WEEK,

    @SerialName("month")
    MONTH,

    @SerialName("year")
    YEAR,

    /** Since the first day the records know of. */
    @SerialName("all")
    ALL,
}

/** The figures of the week, the month or the year [ProgressSpan] names, up to today. */
@Serializable
data class ProgressFigures(
    /**
     * In the mushaf and the tafsir together. `null`, as [pages], without a wird ever: the app counts no reading before
     * there is one, and has nothing to say of what the reader read.
     */
    val minutes: Int?,
    val pages: Int?,
    /** Whether anything was read. It can be with no whole minute or no page: a figure of zero then says nothing true. */
    val read: Boolean,
    /** Days with every wird of the day done, of the days there was one on. Today is one only once it is done. */
    val done: Int,
    val asked: Int,
    /** [done] of [asked] out of a hundred; `null` until there are enough of them for one day not to swing it. */
    val commitment: Int?,
    /** Days on which something was recited; `null` when the record no longer goes back to the first of them. */
    val recited: Int?,
)

fun progressFigures(
    wird: WirdRecord,
    hifz: HifzRecord,
    span: ProgressSpan,
    today: Int,
): ProgressFigures = figuresIn(period(wird, hifz, span, today), wird, hifz, everything = span == ProgressSpan.ALL)

/** The figures of a [period] that ends today; [everything] when it goes back to the first day there is. */
internal fun figuresIn(
    period: IntRange,
    wird: WirdRecord,
    hifz: HifzRecord,
    everything: Boolean = false,
): ProgressFigures {
    val today = period.last
    val read = wird.days.filter { it.day in period }
    val counted = wird.firstDay() != null
    val judged =
        period
            // Today still waits for what is not done: it is neither kept nor missed. On a day that is over only a wird
            // begun on it waits, and the others are judged without it.
            .map { day -> wirdOn(wird, day, today).stands.filter { it.judged || (it.pending && day == today) } }
            .filter { stands -> stands.isNotEmpty() && stands.none { it.pending } }
    val done = judged.count { stands -> stands.all { it.state == WirdState.DONE } }
    // The record keeps the latest days alone, so once it is full it may have lost some of the period; of all the days
    // it may always have, as the first it kept says nothing of those before.
    val full = hifz.active.size >= KEPT_DAYS
    val whole = !full || (!everything && hifz.active.first() <= period.first)
    return ProgressFigures(
        minutes = if (counted) read.sumOf { it.readSeconds + it.tafsirSeconds } / SECONDS_IN_MINUTE else null,
        pages = if (counted) read.sumOf { it.allPages } else null,
        read = read.any { it.hasReading },
        done = done,
        asked = judged.size,
        commitment = (done * PERCENT / judged.size.toDouble()).takeIf { judged.size >= DAYS_IN_WEEK }?.roundToInt(),
        recited = if (whole) hifz.active.count { it in period } else null,
    )
}

/** Whether the reader has begun anything «تقدّمي» could show. */
fun hasProgress(
    wird: WirdRecord,
    hifz: HifzRecord,
): Boolean = wird.firstDay() != null || hifz.started || hifz.units.isNotEmpty() || hifz.active.isNotEmpty()

private fun period(
    wird: WirdRecord,
    hifz: HifzRecord,
    span: ProgressSpan,
    today: Int,
): IntRange {
    val first =
        when (span) {
            ProgressSpan.WEEK -> periodOf(WirdSpan.WEEK, 0, today).first

            ProgressSpan.MONTH -> periodOf(WirdSpan.MONTH, 0, today).first

            ProgressSpan.YEAR -> periodOf(WirdSpan.YEAR, 0, today).first

            // A day before 1970 is damage, from a clock or a file that was wrong: every day since is walked through.
            ProgressSpan.ALL -> listOfNotNull(wird.firstDay(), hifz.active.firstOrNull(), today).min().coerceAtLeast(0)
        }
    return first..today
}

private const val PERCENT = 100
