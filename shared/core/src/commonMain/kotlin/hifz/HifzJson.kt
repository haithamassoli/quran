package com.haithamassoli.aywabayan.core.hifz

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Fields a later version adds are ignored, so an older app can still read the record. A new name falls back only in a
 * field with a default: a new grade, part or kind of test makes the record unreadable to an older app, which sets it
 * aside.
 */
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
    } catch (_: IllegalArgumentException) {
        // SerializationException is one.
        null
    }

/** Drops what names no place of the mushaf: nothing after this has to check. */
fun HifzRecord.repaired(): HifzRecord {
    // Nothing named is everything: a target that lost its parts would ask for the whole Quran.
    val target = plan.target?.run { copy(scope = scope.repaired()) }?.takeUnless { it.scope.isEverything }

    fun valid(
        id: Int,
        from: Int,
        to: Int,
    ) = MushafUnits.of(id)?.let { from in it.ayahs && to in from..it.lastAyah } == true
    return copy(
        units =
            units
                .filter { valid(it.id, it.from, it.to) }
                .distinctBy { it.id }
                .sortedBy { it.id }
                .map { unit ->
                    val before = unit.before?.takeIf { it.id == unit.id && valid(it.id, it.from, it.to) }
                    unit.told(::valid).copy(before = before?.told(::valid)?.copy(before = null))
                },
        pairs =
            pairs
                .filter { pairOf(it.id) != null }
                .distinctBy { it.id }
                .map { pair ->
                    val before =
                        pair.before?.takeIf { it.id == pair.id }?.run {
                            copy(
                                step = step.coerceIn(0, PAIR_STEPS),
                            )
                        }
                    pair.copy(step = pair.step.coerceIn(0, PAIR_STEPS), before = before)
                },
        // It is named by its number wherever the test is shown.
        tests =
            tests.map { test ->
                test.copy(
                    surah = test.surah?.takeIf { MushafUnits.ofSurah(it).isNotEmpty() },
                    scope = test.scope?.repaired(),
                )
            },
        saved = saved.repairedTests(),
        sweep = sweep.coerceIn(MushafUnits.all.indices),
        day = day?.run { copy(items = items.filter { valid(it.unit, it.from, it.to) }) },
        plan =
            plan.copy(
                minutes = plan.minutes.coerceIn(1, MOST_MINUTES),
                secondsPerPage = plan.secondsPerPage.coerceIn(1, SECONDS_IN_HOUR),
                cycle = plan.cycle?.coerceIn(1, DAYS_IN_YEAR),
                newLines = plan.newLines.coerceIn(0, MOST_LINES),
                target = target,
                goal =
                    plan.goal?.takeIf {
                        target == null && it.nights in 1..DAYS_IN_YEAR &&
                            it.firstPage in 1..it.lastPage && it.lastPage <= MushafUnits.all.last().page
                    },
            ),
    )
}

/** With only the lessons that are of its own ayahs. */
private fun HifzUnit.told(valid: (id: Int, from: Int, to: Int) -> Boolean) =
    copy(learned = learned.filter { valid(id, it.from, it.to) })

private const val MOST_MINUTES = 600
private const val SECONDS_IN_HOUR = 3600
private const val DAYS_IN_YEAR = 366
private const val MOST_LINES = 300
