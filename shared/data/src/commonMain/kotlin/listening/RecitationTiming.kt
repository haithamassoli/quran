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
 * (`{"ayas":[[ayah,start],…],"start":…,"end":…}`) gives where each ayah starts; Quran.com's
 * (`{"ayas":[[ayah,start,end,…],…]}`) and MP3Quran's (`[{"ayah":…,"start_time":…,"end_time":…},…]`, where ayah 0 is
 * the opening) also give where the last one ends.
 *
 * Wahy's alignment skips an ayah here and there, most often the last of a surah. A skipped ayah is heard within the
 * one before it, so both get that one stretch. A response that numbers the ayahs out of order, misses the first one
 * or more than [MAX_MISSING], is refused, so a stretch never plays the wrong ayah.
 *
 * @param openings the ayah of the mushaf that each timed ayah opens, null for one that begins inside an ayah of the
 * mushaf (`timedAyahs` in core): a recitation of Warsh is timed by another count. An ayah of the mushaf that opens
 * none is heard like a skipped one.
 */
internal fun parseTiming(
    timing: SurahTiming,
    text: String,
    ayahCount: Int,
    openings: List<Int?> = (1..ayahCount).toList(),
): List<AyahSpan> {
    val root =
        runCatching { Json.parseToJsonElement(text) }.getOrElse { throw IOException("Unreadable timing", it) }
    val timed = if (timing is SurahTiming.Mp3Quran) mp3QuranRows(root) else rows(root)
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
            is SurahTiming.QuranCom, is SurahTiming.Mp3Quran -> {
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

/** MP3Quran's rows in the same form, without the opening. A row that lacks a number is empty, and so refused. */
private fun mp3QuranRows(root: JsonElement): List<List<Long>> =
    (root as? JsonArray)
        ?.map { row ->
            val names = listOf("ayah", "start_time", "end_time")
            names.mapNotNull { row.long(it) }.takeIf { it.size == names.size }.orEmpty()
        }?.filter { it.firstOrNull() != 0L }
        .orEmpty()

/**
 * The timed ayahs under the numbers of the mushaf, without those that begin inside one of its ayahs. Warsh does not
 * count the basmala of al-Fatihah: it is what is heard before the first ayah.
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

private fun JsonElement.long(name: String) = ((this as? JsonObject)?.get(name) as? JsonPrimitive)?.longOrNull
