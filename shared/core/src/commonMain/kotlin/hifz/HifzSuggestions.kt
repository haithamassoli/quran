package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Why a ready test is offered, in the order they are. */
@Serializable
enum class HifzSuggestionKind {
    /** The pages of the reader's goal, or tonight's. [HifzSuggestion.count]: the days until it, 0 from its day on. */
    @SerialName("goal")
    GOAL,

    /** The ayahs that went wrong lately, [HifzSuggestion.count] of them. */
    @SerialName("slips")
    SLIPS,

    /** The similar ayahs that are due, [HifzSuggestion.count] pairs. */
    @SerialName("pairs")
    PAIRS,

    /** A juz just memorized whole, number [HifzSuggestion.count]. */
    @SerialName("juz")
    JUZ,

    /** Weak or forgotten: [HifzSuggestion.count] pages in all. */
    @SerialName("weak")
    WEAK,

    /** Not recited for [HifzSuggestion.count] days or longer. */
    @SerialName("idle")
    IDLE,

    /** Never recited to the app: [HifzSuggestion.count] pages in all. */
    @SerialName("untested")
    UNTESTED,

    /** From what the reader knows best. */
    @SerialName("calm")
    CALM,
}

/** A test ready to take, made from what the record says of this reader. */
@Serializable
data class HifzSuggestion(
    val kind: HifzSuggestionKind,
    val request: HifzRequest,
    val count: Int = 0,
    /** What it is about, to be named on its card. */
    val places: List<HifzPlace> = emptyList(),
)

/**
 * The tests worth taking [today], the most useful first and [SHOWN_SUGGESTIONS] at the most. Worked out from the record
 * and the day alone: they stay the same all day unless a recitation or a test changes what they are about, and nothing
 * the reader did not memorize is ever in them. [kept] are the comparisons of similar ayahs the reader saved.
 */
fun hifzSuggestions(
    record: HifzRecord,
    today: Int,
    kept: Set<String> = emptySet(),
): List<HifzSuggestion> = Suggester(record, today).all(kept)

private class Suggester(
    private val record: HifzRecord,
    private val today: Int,
) {
    private val standing = record.units.map { Standing(it, today) }
    private val weak = standing.filter { it.state.weak > 0 || it.firmness in FaintStrengths }

    fun all(kept: Set<String>): List<HifzSuggestion> =
        listOfNotNull(goal(), slips(), pairs(kept), juz(), weak(), idle(), untested(), calm()).take(SHOWN_SUGGESTIONS)

    private fun goal(): HifzSuggestion? {
        val goal = record.plan.goal?.takeIf { today <= it.lastDay } ?: return null
        val nights = goal.night(1 + today - goal.day).mapTo(mutableSetOf()) { it.id }
        val about =
            record.units.filter {
                if (nights.isEmpty()) {
                    it.mushaf.page in goal.firstPage..goal.lastPage
                } else {
                    it.id in
                        nights
                }
            }
        return about(HifzSuggestionKind.GOAL, about, (goal.day - today).coerceAtLeast(0))
    }

    private fun slips(): HifzSuggestion? {
        val slips = record.slips(today).ifEmpty { return null }
        val places = slips.map { ayahAt(it) }.map { HifzPlace(it.surah, it.ayah, it.ayah) }
        return HifzSuggestion(
            HifzSuggestionKind.SLIPS,
            request(HifzScope(ayahs = slips), slips.size),
            slips.size,
            places,
        )
    }

    private fun pairs(kept: Set<String>): HifzSuggestion? {
        val due = record.duePairs(today, kept).takeIf { it.isNotEmpty() } ?: return null
        val request = HifzRequest(1, Mushaf.PAGE_COUNT, listOf(HifzQuestionKind.SIMILAR), due.size, pairs = due)
        val memorized = record.memorized
        val known = due.mapNotNull(::pairOf).map { (one, other) -> if (one in memorized) one else other }
        val places = known.map { HifzPlace(it.surah, it.ayah, it.ayah) }
        return HifzSuggestion(HifzSuggestionKind.PAIRS, request, due.size, places)
    }

    private fun juz(): HifzSuggestion? =
        record.juzToTest()?.let { HifzSuggestion(HifzSuggestionKind.JUZ, juzRequest(it), it) }

    private fun weak(): HifzSuggestion? {
        val worst = weak.sortedWith(compareBy({ it.firmness }, { it.state.last ?: 0 })).take(PICKED_UNITS)
        return about(HifzSuggestionKind.WEAK, worst.map { it.unit }, weak.pages())
    }

    private fun idle(): HifzSuggestion? {
        val waiting = (standing - weak.toSet()).filter { it.waited >= IDLE_DAYS }.sortedByDescending { it.waited }
        val longest = waiting.take(PICKED_UNITS)
        return about(HifzSuggestionKind.IDLE, longest.map { it.unit }, longest.minOfOrNull { it.waited } ?: 0)
    }

    private fun untested(): HifzSuggestion? {
        val unheard = standing.filter { it.firmness == HifzStrength.UNTESTED }
        return about(HifzSuggestionKind.UNTESTED, unheard.map { it.unit }.ofToday(), unheard.pages())
    }

    private fun calm(): HifzSuggestion? {
        val firm = standing.filter { it.firmness == HifzStrength.STRONG && it.state.weak == 0 && it.waited < IDLE_DAYS }
        return about(HifzSuggestionKind.CALM, firm.map { it.unit }.ofToday(), 0)
    }

    private fun about(
        kind: HifzSuggestionKind,
        units: List<HifzUnit>,
        count: Int,
    ): HifzSuggestion? {
        if (units.isEmpty()) return null
        val request = request(HifzScope(units = units.map { it.id }.sorted()), READY_QUESTIONS)
        return HifzSuggestion(kind, request, count, units.places())
    }

    /** Some that follow each other, others each day. */
    private fun List<HifzUnit>.ofToday(): List<HifzUnit> {
        val groups = chunked(PICKED_UNITS)
        return if (groups.isEmpty()) emptyList() else groups[today.mod(groups.size)]
    }
}

private class Standing(
    val unit: HifzUnit,
    today: Int,
) {
    val state = unit.state
    val firmness = unit.firmness

    /** Days since it was recited; 0 for what never was, which is [HifzSuggestionKind.UNTESTED] and not forgotten. */
    val waited = state.last?.let { today - it } ?: 0
}

private fun List<Standing>.pages(): Int = distinctBy { it.unit.mushaf.page }.size

private fun request(
    scope: HifzScope,
    count: Int,
) = scopeRequest(scope, listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.COMPLETE), count)

private class Slip(
    val ayah: Int,
    val times: Int,
    val last: Long,
)

/** The ayahs that went wrong most, by place. One leaves when a later test of single ayahs found it right. */
private fun HifzRecord.slips(today: Int): List<Int> {
    val held = mutableMapOf<String, Long>()
    for (test in tests) for (ayah in test.held) held[ayah] = maxOf(held[ayah] ?: 0, test.at)
    return units
        .flatMap { unit ->
            unit.results
                .filter { today - it.day <= SLIP_DAYS }
                .flatMap { result -> result.ayahs.filter { it in unit.from..unit.to }.map { it to result.at } }
                .groupBy({ it.first }, { it.second })
                .map { (ayah, times) -> Slip(ayahIndex(unit.mushaf.surah, ayah), times.size, times.max()) }
        }.filter { it.last > (held["${ayahAt(it.ayah)}"] ?: 0) }
        .sortedWith(compareByDescending<Slip> { it.times }.thenByDescending { it.last })
        .take(MOST_SLIPS)
        .map { it.ayah }
        .sorted()
}

const val SHOWN_SUGGESTIONS = 4
private const val READY_QUESTIONS = 5
private const val MOST_SLIPS = 5
private const val PICKED_UNITS = 5

/** Our estimates, like the others of «حفظي»: no one has been asked yet. */
private const val SLIP_DAYS = 30
private const val IDLE_DAYS = 21
private val FaintStrengths = setOf(HifzStrength.LOST, HifzStrength.WEAK)
