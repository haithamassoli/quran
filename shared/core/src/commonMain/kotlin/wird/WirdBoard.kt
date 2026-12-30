package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.Serializable

// All the wirds over a week, a month or a year: the table, the calendar and the bars of «تقدّمي».

/** One wird over the days of a [WirdBoard], a day after the other. None over a year, which shows whole months. */
@Serializable
data class WirdLine(
    val kind: WirdKind,
    val cells: List<WirdStand>,
    val surah: Int? = null,
)

/** A day of a week or a month, or a month of a year by its first day. */
@Serializable
data class WirdSquare(
    val day: Int,
    /** Of a month: the days on which every wird was done, of those that asked for one. */
    val whole: WirdWhole,
)

@Serializable
data class WirdBoard(
    val first: Int,
    val last: Int,
    val lines: List<WirdLine>,
    val days: List<WirdSquare>,
    /** Days on which every wird was done, of those that asked for any. Today is one of them only once it is done. */
    val done: Int,
    val asked: Int,
    /** [done] of [asked] out of a hundred; `null` until there are enough of them for one day not to swing it. */
    val commitment: Int?,
    /** Minutes with the mushaf and with the tafsir. */
    val minutes: Int,
    val tafsir: Int,
    /** Pages read. */
    val read: Int,
    /** Whether there is an earlier period to look at. */
    val earlier: Boolean,
)

/** The [span] that is [ago] of them before the one [today] is in, of every wird there was on one of its days. */
fun wirdBoard(
    record: WirdRecord,
    span: WirdSpan,
    ago: Int,
    today: Int,
): WirdBoard {
    val period = periodOf(span, ago, today)
    // The months to come of a year have nothing to say, and each of their days would be worked out for it.
    val shown = if (span == WirdSpan.YEAR) period.first..minOf(period.last, today) else period
    val read = shown.map(record::readOn)
    val lines =
        (
            WirdKind.entries.filter { it != WirdKind.SURAH }.map { it to null } +
                record.surahs.keys
                    .sorted()
                    .map { WirdKind.SURAH to it }
        ).map { (kind, surah) ->
            val cells =
                read.map { if (surah == null) record.stand(kind, it, today) else record.stand(surah, it, today) }
            WirdLine(kind, cells, surah)
        }.filter { line -> line.cells.any { it.state != WirdState.NONE } }
    val days =
        shown.mapIndexed { at, day ->
            WirdSquare(day, lines.map { it.cells[at] }.whole(paused = record.pauseOn(day) != null))
        }
    val judged =
        days
            .filter {
                it.day < today || it.whole.state == WirdState.DONE
            }.filter { it.isJudged(lines, period.first) }
    val done = judged.count { it.whole.state == WirdState.DONE }
    val firstDay = record.firstDay()
    return WirdBoard(
        first = period.first,
        last = period.last,
        lines = if (span == WirdSpan.YEAR) emptyList() else lines,
        days = if (span == WirdSpan.YEAR) period.months(judged) else days,
        done = done,
        asked = judged.size,
        commitment = commitmentOf(done, judged.size),
        minutes = read.sumOf { it.readSeconds } / SECONDS_IN_MINUTE,
        tafsir = read.sumOf { it.tafsirSeconds } / SECONDS_IN_MINUTE,
        read = read.sumOf { it.allPages },
        earlier = firstDay != null && firstDay < period.first,
    )
}

/** As for one wird ([WirdStand.judged]): the day one began, a rest and a pause are held against nobody. */
private fun WirdSquare.isJudged(
    lines: List<WirdLine>,
    first: Int,
): Boolean = lines.any { it.cells[day - first].judged }

private fun IntRange.months(judged: List<WirdSquare>): List<WirdSquare> {
    val byMonth = judged.groupBy { monthOf(it.day) }
    val start = monthOf(first)
    return List(MONTHS_IN_YEAR) { at ->
        val days = byMonth[start + at].orEmpty()
        val done = days.count { it.whole.state == WirdState.DONE }
        val state =
            when {
                days.isEmpty() -> WirdState.NONE
                done == days.size -> WirdState.DONE
                done > 0 -> WirdState.PART
                else -> WirdState.MISSED
            }
        WirdSquare(firstOf(start + at), WirdWhole(state, done, days.size, done / days.size.coerceAtLeast(1).toDouble()))
    }
}
