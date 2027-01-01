package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.practice.AyahSpan
import com.haithamassoli.aywabayan.core.practice.SurahTiming
import com.haithamassoli.aywabayan.core.practice.ayahSpans
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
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
 * (but see [withOpeningAyah]) or more than [MAX_MISSING], is refused, so a stretch never plays the wrong ayah.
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
    val timed =
        when (timing) {
            is SurahTiming.Wahy, is SurahTiming.QuranCom -> rows(root)
            is SurahTiming.Mp3Quran -> mp3QuranRows(root).asFirstHeard().withOpeningAyah()
            is SurahTiming.Itqan -> itqanRows(root).asFirstHeard()
        }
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

/** Wahy's and Quran.com's rows: the numbers at the start of each. */
private fun rows(root: JsonElement): List<List<Long>> =
    ((root as? JsonObject)?.get("ayas") as? JsonArray)?.map { (it as? JsonArray)?.numbers().orEmpty() }.orEmpty()

/** MP3Quran's rows in the same form. A row that lacks a number is empty, and so refused. */
private fun mp3QuranRows(root: JsonElement): List<List<Long>> =
    when (root) {
        is JsonArray -> root.map { it.longs("ayah", "start_time", "end_time") }
        else -> (root["data"]["ayahs"] as? JsonArray)?.map { (it as? JsonArray)?.numbers().orEmpty() }.orEmpty()
    }

private fun itqanRows(root: JsonElement): List<List<Long>> =
    (((root["results"] as? JsonArray)?.singleOrNull())["ayahs_timings"] as? JsonArray)
        ?.map { row ->
            val ayah =
                (row["ayah_key"] as? JsonPrimitive)
                    ?.content
                    ?.split(':')
                    ?.getOrNull(1)
                    ?.toLongOrNull()
            val times = row.longs("start_ms", "end_ms")
            if (ayah == null || times.isEmpty()) emptyList() else listOf(ayah) + times
        }.orEmpty()

/**
 * Each ayah once, where it is first heard, without the opening. The last ends where the recitation does, which is later
 * than its first time when the reciter went back. A row that goes back to an ayah not heard yet stays, and is refused.
 */
private fun List<List<Long>>.asFirstHeard(): List<List<Long>> {
    if (any { it.isEmpty() }) return this
    val heard = mutableSetOf<Long>()
    val recited = filter { it[0] > 0 }
    val first = recited.filter { heard.add(it[0]) }
    val end = recited.lastOrNull()?.getOrNull(2) ?: return first
    return first.dropLast(1) + listOf(first.last().take(2) + end)
}

/**
 * MP3Quran leaves out a first ayah it does not hear: in al-Fatihah the basmala, from a reciter who does not say it
 * aloud. What comes before the second ayah can only be the first and the opening, so both are heard from the beginning
 * of the file.
 */
private fun List<List<Long>>.withOpeningAyah(): List<List<Long>> {
    val first = firstOrNull()?.takeIf { it.firstOrNull() == 2L } ?: return this
    return listOf(listOf(1L, 0L), listOf(2L, 0L) + first.drop(2)) + drop(1)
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

private fun JsonArray.numbers(): List<Long>? =
    takeWhile { it is JsonPrimitive }
        .map { it.jsonPrimitive.longOrNull ?: return null }
        .takeIf { it.size >= 2 }

private operator fun JsonElement?.get(name: String): JsonElement? = (this as? JsonObject)?.get(name)

private fun JsonElement.long(name: String) = (this[name] as? JsonPrimitive)?.longOrNull

/** The numbers under [names], or none when one is missing. */
private fun JsonElement.longs(vararg names: String): List<Long> =
    names.mapNotNull { long(it) }.takeIf { it.size == names.size }.orEmpty()
