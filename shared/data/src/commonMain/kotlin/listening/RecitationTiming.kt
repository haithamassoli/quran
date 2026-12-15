package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.practice.AyahSpan
import com.haithamassoli.aywabayan.core.practice.SurahTiming
import com.haithamassoli.aywabayan.core.practice.ayahSpans
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okio.IOException

/**
 * Reads Wahy's timings of one surah file into one [AyahSpan] per ayah. Its own alignment
 * (`{"ayas":[[ayah,start],…],"start":…,"end":…}`) gives where each ayah starts; Quran.com's
 * (`{"ayas":[[ayah,start,end,…],…]}`) also gives where the last one ends.
 *
 * Wahy's alignment skips an ayah here and there, most often the last of a surah. A skipped ayah is heard within the
 * one before it, so both get that one stretch. A response that numbers the ayahs out of order, misses the first one
 * or more than [MAX_MISSING], is refused, so a stretch never plays the wrong ayah.
 */
internal fun parseTiming(
    timing: SurahTiming,
    text: String,
    ayahCount: Int,
): List<AyahSpan> {
    val root =
        runCatching { Json.parseToJsonElement(text).jsonObject }
            .getOrElse { throw IOException("Unreadable timing", it) }
    val ayas = (root["ayas"] as? JsonArray)?.map { (it as? JsonArray)?.numbers().orEmpty() }.orEmpty()
    if (!fits(ayas, ayahCount)) throw IOException("Timing does not match the surah")
    val numbers = ayas.map { it[0] }
    val starts = ayas.map { it[1] }
    val spans =
        when (timing) {
            is SurahTiming.Wahy -> {
                ayahSpans(starts, root.long("start"), root.long("end"))
            }

            // The last timed ayah's own end would cut off a last ayah the timing skipped: run to the file's end then.
            is SurahTiming.QuranCom -> {
                ayahSpans(starts, null, ayas.last().getOrNull(2).takeIf { numbers.last() == ayahCount.toLong() })
            }
        }
    val byAyah = numbers.zip(spans).toMap()
    var last = spans.first()
    return (1..ayahCount).map { ayah -> (byAyah[ayah.toLong()] ?: last).also { last = it } }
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

private fun JsonObject.long(name: String) = (this[name] as? JsonPrimitive)?.longOrNull
