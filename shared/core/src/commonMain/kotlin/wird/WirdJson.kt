package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Fields a later version adds are ignored, so an older app can still read the record. */
private val wirdJson =
    Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }

fun encodeWird(record: WirdRecord): String = wirdJson.encodeToString(WirdRecord.serializer(), record)

/** A command as a notification carries it, for the answer that undoes another. */
fun encodeWirdCommand(command: WirdCommand): String = wirdJson.encodeToString(WirdCommand.serializer(), command)

/** `null` for a text no command was written as. */
fun decodeWirdCommand(text: String): WirdCommand? =
    try {
        wirdJson.decodeFromString(WirdCommand.serializer(), text)
    } catch (_: IllegalArgumentException) {
        // SerializationException is one.
        null
    }

/** The record as a backup carries it. */
fun WirdRecord.toJson(): JsonObject = wirdJson.encodeToJsonElement(WirdRecord.serializer(), this).jsonObject

/** The stored record, or `null` when [text] is not one; the caller keeps such a text aside. */
fun decodeWird(text: String): WirdRecord? =
    try {
        wirdJson.decodeFromString(WirdRecord.serializer(), text).repaired()
    } catch (_: IllegalArgumentException) {
        // SerializationException is one.
        null
    }

/** Drops what no command could have written: nothing after this has to check. */
fun WirdRecord.repaired(): WirdRecord =
    copy(
        reading = reading.repaired(),
        tafsir = tafsir.repaired(),
        khatmaDays = khatmaDays.repaired(),
        surahs =
            surahs
                .filter { (surah, goals) ->
                    surah in 1..SURAHS && goals.isNotEmpty()
                }.mapValues { it.value.repaired() },
        khatma =
            khatma?.takeIf { it.first in 1..it.last && it.last <= MUSHAF_PAGES }?.run {
                copy(
                    rate = rate.coerceIn(1, pages),
                    quarters = quarters?.coerceIn(1, Quarters.COUNT)?.takeIf { end == null },
                    read = read.filterTo(mutableSetOf()) { it in first..last },
                )
            },
        days = days.sortedBy { it.day }.distinctBy { it.day },
        pauses = pauses.filter { it.until == null || it.until > it.from }.sortedBy { it.from },
    )

private fun List<WirdGoal>.repaired() =
    sortedBy { it.from }.map { goal ->
        goal.copy(amounts = List(DAYS_IN_WEEK) { goal.amounts.getOrElse(it) { 0 }.coerceIn(0, MOST_A_DAY) })
    }

/** Pages as «1-20,45»: a khatma is one run of pages for most of its life, and 604 numbers would fill the record. */
internal object PagesSerializer : KSerializer<Set<Int>> {
    override val descriptor = PrimitiveSerialDescriptor("Pages", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: Set<Int>,
    ) {
        val runs = mutableListOf<IntRange>()
        for (page in value.sorted()) {
            val last = runs.lastOrNull()
            if (last?.last == page - 1) runs[runs.lastIndex] = last.first..page else runs += page..page
        }
        encoder.encodeString(
            runs.joinToString(",") {
                if (it.first ==
                    it.last
                ) {
                    "${it.first}"
                } else {
                    "${it.first}-${it.last}"
                }
            },
        )
    }

    override fun deserialize(decoder: Decoder): Set<Int> =
        decoder
            .decodeString()
            .split(',')
            .filter { it.isNotBlank() }
            .flatMapTo(mutableSetOf()) { run ->
                val ends = run.split('-').map { it.trim().toInt().coerceIn(1, MUSHAF_PAGES) }
                ends.first()..ends.last()
            }
}

/** Minutes or pages: the most a day can be asked for. */
const val MOST_A_DAY = 600
