package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.practice.SimilarSlip
import kotlinx.serialization.Serializable

/**
 * Two similar ayahs the reader mixed, or was asked to tell apart. A pair they mixed comes back at widening gaps
 * ([PairGaps]) until they told it apart each time; one they never mixed is only remembered as known. The pairs nobody
 * asked about are not here: a reader of the whole Quran has more than a thousand, and a list of them would be a debt.
 */
@Serializable
data class HifzPair(
    /** [pairId] of the two. */
    val id: String,
    /** The gaps behind it, [PAIR_STEPS] when it is settled. */
    val step: Int = 0,
    /** The day it was last mixed, or last told apart when it was due. */
    val last: Int = 0,
    /** The day it was last looked at because it was due: what a day asks of a reader is counted by it. */
    val asked: Int = 0,
    /** Never mixed: it is here for a comparison the reader keeps, and rests when they no longer do. */
    val kept: Boolean = false,
    /** Unix milliseconds of the take or the test that says so: sent again, it corrects what it said. */
    val at: Long = 0,
    /** What it was before [at]. */
    val before: HifzPair? = null,
)

/** What a take or a test says of a pair. */
@Serializable
data class HifzPairResult(
    /** [pairId] of the two. */
    val id: String,
    val mixed: Boolean,
    /** The reader keeps this comparison to review: told apart once does not settle it. */
    val kept: Boolean = false,
)

/** Days between one look at a mixed pair and the next. */
internal val PairGaps = listOf(1, 3, 7, 14)

/** [HifzPair.step] of a pair the reader no longer mixes. */
const val PAIR_STEPS = 4

/** As many as are asked of a reader in a day: a minute, whatever they mixed. */
const val PAIRS_A_DAY = 3

private const val KEPT_PAIRS = 500

/** The two ayahs as `surah:ayah|surah:ayah`, the earlier first: what a saved comparison is kept by, too. */
fun pairId(
    a: AyahKey,
    b: AyahKey,
): String = if (a < b) "$a|$b" else "$b|$a"

/** The ayahs of a [pairId], or `null` when [id] is none. */
fun pairOf(id: String): Pair<AyahKey, AyahKey>? {
    val ayahs = id.split('|').mapNotNull(AyahKey::parse).distinct()
    return if (ayahs.size == 2 && pairId(ayahs[0], ayahs[1]) == id) ayahs[0] to ayahs[1] else null
}

/** The ayahs a reader memorized. Two of the same ayahs are equal, so that what is worked out from one can be kept. */
class MemorizedAyahs internal constructor(
    units: List<HifzUnit>,
) {
    private val ayahs = BooleanArray(TOTAL_AYAHS)

    init {
        for (unit in units) {
            val surah = MushafUnits.of(unit.id)?.surah ?: continue
            for (ayah in unit.from..unit.to) ayahs[ayahIndex(surah, ayah)] = true
        }
    }

    val isEmpty: Boolean = ayahs.none { it }

    operator fun contains(ayah: AyahKey): Boolean = ayahs[ayahIndex(ayah.surah, ayah.ayah)]

    override fun equals(other: Any?) = other is MemorizedAyahs && ayahs.contentEquals(other.ayahs)

    override fun hashCode() = ayahs.contentHashCode()
}

/**
 * Nothing until the reader said where they stand: the few pages a recitation left in the record are not what they
 * memorized, and comparing within them alone would hide the rest.
 */
val HifzRecord.memorized: MemorizedAyahs get() = MemorizedAyahs(if (started) units else emptyList())

/** The pairs of [slips] with a place the reader memorized. One without a second place counts when it can only be one. */
fun slipPairs(
    slips: List<SimilarSlip>,
    memorized: MemorizedAyahs,
): List<HifzPairResult> =
    slips
        .mapNotNull { slip ->
            val others = slip.card.places.map { it.ayah } - slip.from
            val other =
                slip.to ?: others.singleOrNull() ?: slip.card.others(slip.from, memorized::contains).singleOrNull()
            other?.takeIf { slip.from in memorized || it in memorized }?.let { pairId(slip.from, it) }
        }.distinct()
        .map { HifzPairResult(it, mixed = true) }

/** What the [HifzQuestionKind.SIMILAR] questions of a test say; [kept] are the comparisons the reader saved. */
fun answeredPairs(
    answers: List<HifzAnswer>,
    kept: Set<String> = emptySet(),
): List<HifzPairResult> =
    answers
        .filter { it.question.kind == HifzQuestionKind.SIMILAR }
        .groupBy { pairId(ayahAt(it.question.ayah), ayahAt(it.question.first)) }
        .map { (id, same) -> HifzPairResult(id, same.any { it.grade <= HifzStrength.WEAK }, id in kept) }

/** [results] of the take or test [at]; sent again without a pair, it takes back what it said of it. */
internal fun HifzRecord.paired(
    at: Long,
    results: List<HifzPairResult>,
    today: Int,
): HifzRecord {
    val said = results.filter { pairOf(it.id) != null }.associateBy { it.id }
    val untouched = pairs.filter { it.id !in said }.mapNotNull { if (it.at == at) it.before else it }
    val known = pairs.associateBy { it.id }
    val changed = said.values.map { known[it.id].after(it, at, today) }
    // The settled ones that were looked at longest ago make room.
    val kept =
        (untouched + changed)
            .sortedWith(compareByDescending<HifzPair> { it.step < PAIR_STEPS }.thenByDescending { it.last })
            .take(KEPT_PAIRS)
    return copy(pairs = kept.sortedBy { it.id })
}

private fun HifzPair?.after(
    result: HifzPairResult,
    at: Long,
    today: Int,
): HifzPair {
    // A take corrected after a later one was heard no longer has a say.
    if (this != null && at < this.at) return this
    val corrected = this?.at == at
    val past = if (corrected) this?.before else this
    // Correcting it another day must not make it of that day.
    val day = if (corrected) this?.last ?: today else today
    // A comparison saved after its pair was only found known starts as one nobody asked about.
    val known = past?.takeUnless { result.kept && it.foundKnown }
    val due = known?.due(day) ?: result.kept
    val told = if (result.mixed) HifzPair(result.id, step = 0, last = day) else known.toldApart(result, due, day)
    return told.copy(asked = if (due) day else known?.asked ?: 0, at = at, before = past?.copy(before = null))
}

private fun HifzPair?.toldApart(
    result: HifzPairResult,
    due: Boolean,
    day: Int,
): HifzPair =
    when {
        this == null -> HifzPair(result.id, step = if (result.kept) 1 else PAIR_STEPS, last = day, kept = result.kept)

        // Told apart again too soon says nothing of what will be left of it later.
        !due -> this

        else -> copy(step = step + 1, last = day)
    }

/** The reader mixed the two and has not settled them since. */
internal val HifzPair.unsettled get() = step < PAIR_STEPS && !kept

/** Settled by the first question about it: it never had to come back. */
private val HifzPair.foundKnown get() = step >= PAIR_STEPS && asked == 0

/** Whether it is time to look at the pair again. */
fun HifzPair.due(today: Int): Boolean = daysLeft(today) == 0

/** Days until it is time to look at it again, 0 from that day on; `null` when it is settled. */
internal fun HifzPair.daysLeft(today: Int): Int? =
    PairGaps.getOrNull(step)?.let { (last + it - today).coerceAtLeast(0) }

/** The pairs the reader mixes, with the comparisons they [kept] to review; those of nothing memorized are left out. */
internal fun HifzRecord.mixing(kept: Set<String>): List<HifzPair> {
    val memorized = memorized
    val going = pairs.filter { it.step < PAIR_STEPS && (!it.kept || it.id in kept) }
    val known = pairs.filterNot { it.foundKnown }.mapTo(mutableSetOf()) { it.id }
    return (going + (kept - known).map { HifzPair(it) })
        .filter { pair -> pairOf(pair.id)?.let { (a, b) -> a in memorized || b in memorized } == true }
}

/**
 * The pairs to look at [today], [PAIRS_A_DAY] at the most with those already looked at today, told apart or not: the
 * ones mixed last first, as they are the least firm. What is left waits, without adding up.
 */
fun HifzRecord.duePairs(
    today: Int,
    kept: Set<String> = emptySet(),
): List<String> =
    mixing(kept)
        .filter { it.due(today) }
        .sortedWith(compareBy<HifzPair> { it.step }.thenByDescending { it.last })
        .take((PAIRS_A_DAY - pairs.count { it.asked == today }).coerceAtLeast(0))
        .map { it.id }
