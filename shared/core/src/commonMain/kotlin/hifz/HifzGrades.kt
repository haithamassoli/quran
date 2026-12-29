package com.haithamassoli.aywabayan.core.hifz

import kotlin.math.ceil

/**
 * How a recitation of [lines] lines went when [faults] of them had a mistake or needed help. Judged by the page, so a
 * short surah is not failed for one slip.
 */
fun hifzGrade(
    faults: Int,
    lines: Int,
): HifzStrength {
    val perPage = faults.toDouble() * PAGE_LINES / lines.coerceAtLeast(SHORTEST)
    return when {
        perPage <= 1 -> HifzStrength.STRONG
        perPage <= MOST_FAIR -> HifzStrength.FAIR
        perPage <= MOST_WEAK -> HifzStrength.WEAK
        else -> HifzStrength.LOST
    }
}

/** Where the unit stands now. */
val HifzUnit.state: HifzState get() = results.fold(base, HifzState::after)

/** How firm it is by all that is known: as recited, or as the reader said while nothing was. */
internal val HifzUnit.firmness: HifzStrength
    get() = state.run { if (strength == HifzStrength.UNTESTED) claim ?: strength else strength }

val HifzUnit.mushaf: MushafUnit get() = MushafUnits.all[id]

val HifzUnit.lines: Int get() = mushaf.lines(from, to)

internal fun HifzState.after(result: HifzResult): HifzState {
    if (result.probe) return probed(result)
    val good = result.grade >= HifzStrength.FAIR
    // Repeating it at once is good practice but proves nothing about tomorrow.
    val again = last == result.day
    return copy(
        step =
            when {
                step >= HIFZ_STEPS -> step
                !good -> (step - 1).coerceAtLeast(0)
                again -> step
                else -> step + 1
            },
        weak =
            when (result.grade) {
                HifzStrength.LOST -> 1
                HifzStrength.WEAK -> WEAK_GAP
                else -> if (again) weak else widened(result.grade)
            },
        strength = result.grade,
        last = result.day,
        faults = result.faults,
    )
}

private fun HifzState.probed(result: HifzResult): HifzState =
    if (result.grade >= HifzStrength.FAIR) {
        this
    } else {
        copy(
            weak = if (weak == 0) WEAK_GAP else minOf(weak, WEAK_GAP),
            strength = if (strength == HifzStrength.STRONG) HifzStrength.FAIR else strength,
            faults = maxOf(faults, 1),
        )
    }

/** A repaired unit is seen again later each time, until it is left to the round. */
private fun HifzState.widened(grade: HifzStrength): Int {
    val next = ceil(weak * if (grade == HifzStrength.STRONG) STRONG_GROWTH else FAIR_GROWTH).toInt()
    return if (next >= REPAIRED) 0 else next
}

/**
 * What was memorized of it in the app and when. A record from before [HifzUnit.learned] has only the day of its latest
 * lesson, and what it was before that until it is recited again.
 */
internal val HifzUnit.lessons: List<HifzLearned>
    get() = learned.ifEmpty { state.since?.let { before?.lessons.orEmpty() + beyond(before, it) }.orEmpty() }

/** The ayahs it has beyond [old], as memorized on [day]. */
internal fun HifzUnit.beyond(
    old: HifzUnit?,
    day: Int,
): List<HifzLearned> {
    if (old == null) return listOf(HifzLearned(day, from, to))
    return listOf(from until old.from, old.to + 1..to)
        .filterNot { it.isEmpty() }
        .map { HifzLearned(day, it.first, it.last) }
}

/** When each of [ayahs] was first memorized: two devices can both have had a lesson, or one of them more of it. */
internal fun List<HifzLearned>.firstTimes(ayahs: IntRange): List<HifzLearned> =
    ayahs
        .mapNotNull { ayah -> filter { ayah in it.from..it.to }.minOfOrNull { it.day }?.let { ayah to it } }
        .fold(emptyList()) { parts, (ayah, day) ->
            val last = parts.lastOrNull()?.takeIf { it.day == day && it.to == ayah - 1 }
            if (last == null) parts + HifzLearned(day, ayah, ayah) else parts.dropLast(1) + last.copy(to = ayah)
        }

/** Adds [result], in the place of an earlier one of the same moment. The oldest go into the base. */
internal fun HifzUnit.with(result: HifzResult): HifzUnit {
    val all = (results.filter { it.at != result.at } + result).sortedBy { it.at }
    val old = all.dropLast(KEPT_RESULTS)
    // Recited again, the lesson before is settled.
    val open = before.takeIf { all.size == 1 }
    return copy(
        base = old.fold(base, HifzState::after),
        results = all.takeLast(KEPT_RESULTS),
        before = open,
        // What it was before is about to be forgotten, and tells when the rest of it was memorized.
        learned = lessons,
    )
}

private const val SHORTEST = 5
private const val MOST_FAIR = 3
private const val MOST_WEAK = 6
private const val WEAK_GAP = 3
private const val REPAIRED = 14
private const val STRONG_GROWTH = 2.5
private const val FAIR_GROWTH = 1.5
internal const val KEPT_RESULTS = 8
