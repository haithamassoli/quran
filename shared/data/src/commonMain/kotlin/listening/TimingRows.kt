package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.practice.SurahTiming
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * What each source writes, as `[ayah, start]` or `[ayah, start, end]` for every ayah it timed, in its own count. It is
 * not checked yet: [parseTiming] does, which also describes the formats. MP3Quran may leave out the first ayah
 * ([withOpeningAyah]).
 */
internal fun timedRows(
    timing: SurahTiming,
    root: JsonElement,
): List<List<Long>> =
    when (timing) {
        is SurahTiming.Wahy, is SurahTiming.QuranCom -> rows(root)
        is SurahTiming.Mp3Quran -> mp3QuranRows(root).asFirstHeard().withOpeningAyah()
        is SurahTiming.Itqan -> itqanRows(root).asFirstHeard()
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
    val end = recited.lastOrNull()?.getOrNull(2)
    return if (end == null) first else first.dropLast(1) + listOf(first.last().take(2) + end)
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

private fun JsonArray.numbers(): List<Long>? =
    takeWhile { it is JsonPrimitive }
        .map { it.jsonPrimitive.longOrNull ?: return null }
        .takeIf { it.size >= 2 }

private operator fun JsonElement?.get(name: String): JsonElement? = (this as? JsonObject)?.get(name)

internal fun JsonElement.long(name: String) = (this[name] as? JsonPrimitive)?.longOrNull

/** The numbers under [names], or none when one is missing. */
private fun JsonElement.longs(vararg names: String): List<Long> =
    names.mapNotNull { long(it) }.takeIf { it.size == names.size }.orEmpty()
