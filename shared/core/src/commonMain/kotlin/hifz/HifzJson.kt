package com.haithamassoli.aywabayan.core.hifz

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Fields a later version adds are ignored and names it adds fall back, so an older app can still read the record. */
internal val hifzJson =
    Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }

fun encodeHifz(record: HifzRecord): String = hifzJson.encodeToString(HifzRecord.serializer(), record)

/** The record as a backup carries it. */
fun HifzRecord.toJson(): JsonObject = hifzJson.encodeToJsonElement(HifzRecord.serializer(), this).jsonObject

/**
 * The stored record, or `null` when [text] is not one. The caller keeps such a text aside: starting over must not
 * destroy years of a reader's record that a fixed version could read.
 */
fun decodeHifz(text: String): HifzRecord? =
    try {
        hifzJson.decodeFromString(HifzRecord.serializer(), text).repaired()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

/** Drops what names no place of the mushaf: nothing after this has to check. */
fun HifzRecord.repaired(): HifzRecord {
    fun valid(
        id: Int,
        from: Int,
        to: Int,
    ) = MushafUnits.of(id)?.let { from in it.ayahs && to in from..it.lastAyah } == true
    return copy(
        units = units.filter { valid(it.id, it.from, it.to) }.distinctBy { it.id }.sortedBy { it.id },
        sweep = sweep.coerceIn(MushafUnits.all.indices),
        day = day?.run { copy(items = items.filter { valid(it.unit, it.from, it.to) }) },
        plan =
            plan.copy(
                minutes = plan.minutes.coerceIn(1, MOST_MINUTES),
                secondsPerPage = plan.secondsPerPage.coerceIn(1, SECONDS_IN_HOUR),
                cycle = plan.cycle?.coerceIn(1, DAYS_IN_YEAR),
                newLines = plan.newLines.coerceIn(0, MOST_LINES),
                goal =
                    plan.goal?.takeIf {
                        it.firstPage in 1..it.lastPage && it.lastPage <= MushafUnits.all.last().page &&
                            it.nights in 1..DAYS_IN_YEAR
                    },
            ),
    )
}

private const val MOST_MINUTES = 600
private const val SECONDS_IN_HOUR = 3600
private const val DAYS_IN_YEAR = 366
private const val MOST_LINES = 300
