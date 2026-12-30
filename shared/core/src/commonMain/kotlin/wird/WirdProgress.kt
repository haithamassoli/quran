package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class WirdSpan {
    /** From Saturday to Friday. */
    @SerialName("week")
    WEEK,

    @SerialName("month")
    MONTH,

    @SerialName("year")
    YEAR,
}

/** A day of a week or a month, or a month of a year. */
@Serializable
data class WirdBar(
    /** Its first day. */
    val day: Int,
    val value: Int,
    /** What was asked of the day; 0 for a month, and for a day asked in the other unit. */
    val target: Int = 0,
    val state: WirdState = WirdState.NONE,
)

/** One wird over one week, month or year. */
@Serializable
data class WirdProgress(
    val kind: WirdKind,
    val first: Int,
    val last: Int,
    /** Whether the bars, [total] and [before] are pages, and not minutes. */
    val pages: Boolean,
    val bars: List<WirdBar>,
    val total: Int,
    /** Minutes and pages read, whatever the wird asks for. */
    val minutes: Int,
    val read: Int,
    /** Days done of the days there was a portion on. Today is one of them only once it is done. */
    val done: Int,
    val asked: Int,
    /** [done] of [asked] out of a hundred; `null` until there are enough of them for one day not to swing it. */
    val commitment: Int?,
    /** How much of what was asked was read, out of a hundred: 10 minutes of 15 are 67. `null` when nothing was. */
    val share: Int?,
    /** [total] of the period before, up to the same point of it; `null` when there was nothing yet to compare with. */
    val before: Int?,
    /** Whether there is an earlier period to look at. */
    val earlier: Boolean,
    /** The number of the surah, for a [WirdKind.SURAH]. */
    val surah: Int? = null,
)

/** The [span] that is [ago] of them before the one [today] is in. Of the wirds of [WirdKind.SURAH], that of [surah]. */
fun wirdProgress(
    record: WirdRecord,
    kind: WirdKind,
    span: WirdSpan,
    ago: Int,
    today: Int,
    surah: Int? = null,
): WirdProgress {
    val period = periodOf(span, ago, today)
    val goals = if (surah == null) record.goals(kind) else record.surahs[surah].orEmpty()
    val pages =
        surah != null || kind == WirdKind.KHATMA || goals.lastOrNull { !it.ended }?.unit == WirdUnit.PAGES
    val read = period.map(record::readOn)
    val stands = read.map { if (surah == null) record.stand(kind, it, today) else record.stand(surah, it, today) }

    fun valueOn(day: WirdDay) = if (surah == null) valueOf(kind, day, pages) else record.stand(surah, day, today).value
    val values = read.map(::valueOn)
    val judged = stands.filter { it.judged }
    val done = judged.count { it.state == WirdState.DONE }
    val seconds = read.sumOf { if (kind == WirdKind.TAFSIR) it.tafsirSeconds else it.readSeconds }
    val firstDay = record.firstDay()
    return WirdProgress(
        kind = kind,
        first = period.first,
        last = period.last,
        pages = pages,
        bars =
            if (span == WirdSpan.YEAR) {
                period.zip(values).groupBy({ monthOf(it.first) }, { it.second }).map { (month, amounts) ->
                    WirdBar(firstOf(month), amounts.sum())
                }
            } else {
                stands.mapIndexed { at, stand ->
                    // What was asked in the other unit, before the reader changed it, is no line over these bars.
                    val target = if (stand.pages == pages) stand.target else 0
                    WirdBar(period.first + at, values[at], target, stand.state)
                }
            },
        total = values.sum(),
        minutes = seconds / SECONDS_IN_MINUTE,
        read = read.sumOf { it.allPages },
        done = done,
        asked = judged.size,
        commitment = commitmentOf(done, judged.size),
        // A share of each day rather than of the sum: a wird may have changed from minutes to pages in between.
        share =
            judged
                .takeIf { it.isNotEmpty() }
                ?.let { days ->
                    (days.sumOf { minOf(1.0, it.value / it.target.toDouble()) } * PERCENT / days.size).roundToInt()
                },
        before = before(goals, span, ago, today) { valueOn(record.readOn(it)) },
        earlier = firstDay != null && firstDay < period.first,
        surah = surah,
    )
}

/** [done] of [asked] days out of a hundred; `null` while there are few enough of them for one day to swing it. */
internal fun commitmentOf(
    done: Int,
    asked: Int,
): Int? = (done * PERCENT / asked.toDouble()).takeIf { asked >= DAYS_IN_WEEK }?.roundToInt()

private fun before(
    goals: List<WirdGoal>,
    span: WirdSpan,
    ago: Int,
    today: Int,
    valueOn: (Int) -> Int,
): Int? {
    val period = periodOf(span, ago, today)
    val previous = periodOf(span, ago + 1, today)
    // More than in a month without this wird says nothing.
    val began = goals.firstOrNull()?.from
    if (began == null || began > previous.first) return null
    val same = if (today in period) previous.first + (today - period.first) else previous.last
    return (previous.first..minOf(same, previous.last)).sumOf(valueOn)
}

internal fun periodOf(
    span: WirdSpan,
    ago: Int,
    today: Int,
): IntRange =
    when (span) {
        WirdSpan.WEEK -> {
            (weekStart(today) - ago * DAYS_IN_WEEK).let { it until it + DAYS_IN_WEEK }
        }

        WirdSpan.MONTH -> {
            (monthOf(today) - ago).let { firstOf(it) until firstOf(it + 1) }
        }

        WirdSpan.YEAR -> {
            (monthOf(today).floorDiv(MONTHS_IN_YEAR) - ago)
                .times(MONTHS_IN_YEAR)
                .let { firstOf(it) until firstOf(it + MONTHS_IN_YEAR) }
        }
    }

/** The first day the record knows of: a reading, or a goal. */
internal fun WirdRecord.firstDay(): Int? =
    (WirdKind.entries.map(::goals) + surahs.values)
        .mapNotNull { it.firstOrNull()?.from }
        // What an erased record leaves of a day is no reading.
        .plus(listOfNotNull(days.firstOrNull { it != WirdDay(it.day, taps = it.taps) }?.day))
        .minOrNull()

/** Seconds the reader takes for a page of the mushaf, from the last month of reading. */
fun WirdRecord.pace(today: Int): Int {
    val month = days.filter { it.day > today - DAYS_OF_READING && it.day <= today }
    val pages = month.sumOf { it.pages }
    if (pages < PAGES_TO_KNOW_PACE) return USUAL_PACE
    return (month.sumOf { it.seconds } / pages).coerceIn(FASTEST_PACE, SLOWEST_PACE)
}

/** The pace a day's pages by hand are counted at: the reader's own, and the same all day so that undoing is exact. */
internal fun WirdRecord.handPace(read: WirdDay) = if (read.handPages > 0 && read.pace > 0) read.pace else pace(read.day)

/** Seconds a page added by hand counts for on [day]. */
fun WirdRecord.secondsByHand(day: Int): Int = handPace(readOn(day))

/** What a goal comes to: its minutes and pages a week, and the days it takes the whole mushaf. */
@Serializable
data class WirdWeek(
    val minutes: Int,
    val pages: Int,
    val khatma: Int?,
)

fun wirdWeek(
    record: WirdRecord,
    unit: WirdUnit,
    amounts: List<Int>,
    today: Int,
): WirdWeek {
    val pace = record.pace(today)
    val sum = amounts.sum()
    val pages = if (unit == WirdUnit.PAGES) sum.toDouble() else sum * SECONDS_IN_MINUTE / pace.toDouble()
    val minutes = if (unit == WirdUnit.PAGES) sum * pace / SECONDS_IN_MINUTE else sum
    return WirdWeek(
        minutes,
        pages.roundToInt(),
        khatma = if (pages > 0) (MUSHAF_PAGES * DAYS_IN_WEEK / pages).roundToInt() else null,
    )
}

private const val PERCENT = 100
private const val DAYS_OF_READING = 30
private const val PAGES_TO_KNOW_PACE = 10
private const val USUAL_PACE = 120
private const val FASTEST_PACE = 30
private const val SLOWEST_PACE = 600
