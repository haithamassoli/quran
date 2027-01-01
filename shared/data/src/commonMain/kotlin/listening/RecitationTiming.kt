package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.practice.AyahSpan
import com.haithamassoli.aywabayan.core.practice.SurahTiming
import com.haithamassoli.aywabayan.core.practice.ayahSpans
import kotlinx.serialization.json.Json
import okio.IOException

/**
 * Reads the timings of one surah file into one [AyahSpan] per ayah. Wahy's own alignment
 * (`{"ayas":[[ayah,start],…],"start":…,"end":…}`) gives where each ayah starts; the others also give where the last
 * one ends: Quran.com's (`{"ayas":[[ayah,start,end,…],…]}`), MP3Quran's (`{"data":{"ayahs":[[ayah,start,end],…]}}`, or
 * `[{"ayah":…,"start_time":…,"end_time":…},…]` from its former API and on devices that kept it) and Itqan's
 * (`{"results":[{"ayahs_timings":[{"ayah_key":"1:1","start_ms":…,"end_ms":…},…]}]}`).
 *
 * MP3Quran and Itqan list what is heard in order: the opening as ayah 0 or -1, and an ayah again where the reciter goes
 * back to it. An ayah then starts where it is first heard, and what is repeated of the ones before is heard with it.
 *
 * Wahy's alignment skips an ayah here and there, most often the last of a surah. A skipped ayah is heard within the
 * one before it, so both get that one stretch. A response that numbers the ayahs out of order, misses the first one
 * (but see [timedRows]) or more than [MAX_MISSING], is refused, so a stretch never plays the wrong ayah.
 *
 * @param openings the ayah of the mushaf that each timed ayah opens, null for one that begins inside an ayah of the
 * mushaf (`timedAyahs` in core): a recitation of Warsh, for one, is timed by another count. An ayah of the mushaf that
 * opens none is heard like a skipped one.
 */
internal fun parseTiming(
    timing: SurahTiming,
    text: String,
    ayahCount: Int,
    openings: List<Int?> = (1..ayahCount).toList(),
): List<AyahSpan> {
    val root =
        runCatching { Json.parseToJsonElement(text) }.getOrElse { throw IOException("Unreadable timing", it) }
    val timed = timedRows(timing, root)
    if (!fits(timed, openings.size)) throw IOException("Timing does not match the surah")
    val ayas = timed.inMushaf(openings)
    val numbers = ayas.map { it[0] }
    val starts = ayas.map { it[1] }
    val spans =
        when (timing) {
            is SurahTiming.Wahy -> {
                ayahSpans(starts, root.long("start"), root.long("end"))
            }

            // The last timed ayah's own end would cut off a last ayah the timing skipped: run to the file's end then.
            is SurahTiming.QuranCom, is SurahTiming.Mp3Quran, is SurahTiming.Itqan -> {
                ayahSpans(starts, null, timed.last().getOrNull(2).takeIf { timed.last()[0] == openings.size.toLong() })
            }
        }
    val byAyah = numbers.zip(spans).toMap()
    var last = spans.first()
    return (1..ayahCount).map { ayah -> (byAyah[ayah.toLong()] ?: last).also { last = it } }
}

/**
 * The timed ayahs under the numbers of the mushaf, without those that begin inside one of its ayahs. Most counts
 * leave out the basmala of al-Fatihah: it is what is heard before the first ayah.
 */
private fun List<List<Long>>.inMushaf(openings: List<Int?>): List<List<Long>> {
    val ayas = mapNotNull { row -> openings[row[0].toInt() - 1]?.let { listOf(it.toLong(), row[1]) } }
    val first = ayas.firstOrNull() ?: throw IOException("Timing does not match the surah")
    return if (first[0] > 1 && first[1] > 0) listOf(listOf(1L, 0L)) + ayas else ayas
}

/**
 * Whether [ayas] time this surah: numbered from 1 in order, none past its last ayah, at most [MAX_MISSING] missing,
 * and each starting no earlier than the one before.
 */
private fun fits(
    ayas: List<List<Long>>,
    ayahCount: Int,
): Boolean {
    if (ayas.isEmpty() || ayas.any { it.size < 2 }) return false
    val numbers = ayas.map { it[0] }
    return numbers.first() == 1L &&
        numbers.zipWithNext().all { (a, b) -> a < b } &&
        numbers.last() <= ayahCount &&
        ayahCount - numbers.size <= MAX_MISSING &&
        ayas.zipWithNext().all { (a, b) -> a[1] <= b[1] }
}

/** More than this many ayahs of a surah without a time of their own is an alignment of something else. */
private const val MAX_MISSING = 3
