package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import kotlinx.serialization.Serializable

// The wirds that are a surah on days of its own: its pages, when all of them were read, and how it stands on a day.

internal val SURAHS = Surahs.all.size

/** The pages [surah] is on, those it shares with its neighbours among them. */
fun surahPages(surah: Int): IntRange = MushafUnits.ofSurah(surah).let { units -> units.first().page..units.last().page }

/**
 * The surahs read whole with the pages [seen], of those the pages [told] belong to. As in a khatma, a page or two turned
 * too soon to be counted do not take a long surah back once its last page was read; of a short one no page can be missing.
 */
internal fun surahsWhole(
    seen: Set<Int>,
    told: Collection<Int>,
): Set<Int> =
    told
        .flatMapTo(mutableSetOf()) { page -> MushafUnits.ofPage(page).map { it.surah } }
        .filterTo(mutableSetOf()) { surah ->
            val pages = surahPages(surah)
            pages.last in seen && pages.count { it !in seen } <= minOf(TURNED_SOON, pages.count() / PAGES_A_TURN)
        }

/** Where to go on with [surah] on [today]: its first page not read yet. */
fun WirdRecord.surahPage(
    surah: Int,
    today: Int,
): Int {
    val seen = if (days.lastOrNull()?.day == today) now.seen else emptySet()
    return surahPages(surah).run { firstOrNull { it !in seen } ?: first }
}

internal fun WirdRecord.withSurah(
    command: WirdCommand.Surah,
    today: Int,
): WirdRecord {
    if (command.surah !in 1..SURAHS) return this
    val before = surahs[command.surah].orEmpty().filter { it.from < today }
    val amounts = List(DAYS_IN_WEEK) { if (it in command.weekdays) 1 else 0 }
    val goals =
        when {
            amounts.any { it > 0 } -> before + WirdGoal(today, WirdUnit.PAGES, amounts)

            // Begun and given up on one day, it leaves nothing.
            before.isEmpty() -> before

            else -> before + WirdGoal(today, ended = true)
        }
    return copy(surahs = if (goals.isEmpty()) surahs - command.surah else surahs + (command.surah to goals))
}

/**
 * How [surah] stands on the day [read]: whole or not, as a part of it is not «الكهف» of a Friday. Which of its pages
 * were read is only known of the latest day, so one that has passed is done or missed.
 */
internal fun WirdRecord.stand(
    surah: Int,
    read: WirdDay,
    today: Int,
): WirdStand {
    val day = read.day
    val goals = surahs[surah].orEmpty()
    val goal = goals.inForce(day)
    val pages = surahPages(surah)
    val done = surah in read.surahs || surah in read.handSurahs
    val asked = (goal?.on(day) ?: 0) > 0
    val seen = if (day >= today && day == days.lastOrNull()?.day) pages.count { it in now.seen } else 0
    val state =
        when {
            goal == null -> WirdState.NONE
            asked && done -> WirdState.DONE
            pauseOn(day) != null -> WirdState.PAUSED
            !asked -> WirdState.REST
            else -> unfinished(seen, day >= today || goals.isFirst(goal, day))
        }
    val size = pages.count()
    val value = if (done) size else seen.coerceAtMost(size - 1)
    return WirdStand(WirdKind.SURAH, state, pages = true, value, if (asked) size else 0, surah)
}

/** A surah and the day it is next asked for. */
@Serializable
data class WirdNext(
    val surah: Int,
    val day: Int,
)

/** The first surah of the days after [today], for a day that asks for nothing. */
fun WirdRecord.nextSurah(today: Int): WirdNext? =
    (today + 1..today + DAYS_IN_WEEK).firstNotNullOfOrNull { day ->
        val stand = wirdOn(this, day, today).takeUnless { it.paused }?.stands?.find { it.kind == WirdKind.SURAH }
        stand?.surah?.let { WirdNext(it, day) }
    }

/** The days of the week [surah] is read on, 0 for Sunday; none without it. */
fun WirdRecord.surahDays(
    surah: Int,
    day: Int,
): Set<Int> {
    val amounts =
        surahs[surah]
            .orEmpty()
            .inForce(day)
            ?.amounts
            .orEmpty()
    return amounts.indices.filter { amounts[it] > 0 }.toSet()
}

/** The surahs with days of their own on [day], in the order of the mushaf. */
fun WirdRecord.surahsOn(day: Int): List<Int> = surahs.keys.filter { surahDays(it, day).isNotEmpty() }.sorted()

/** Whether there is any wird on [day]: without one nothing is counted. */
fun WirdRecord.follows(day: Int): Boolean =
    WirdKind.entries.any { goalOn(it, day) != null } || surahsOn(day).isNotEmpty()

/** For each so many pages of a surah one may be missing. */
private const val PAGES_A_TURN = 6
