package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SimilarCard
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.search.phrase
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
enum class HifzPairState {
    @SerialName("untested")
    UNTESTED,

    @SerialName("mixing")
    MIXING,

    @SerialName("settled")
    SETTLED,
}

/** What «متشابهات محفوظي» shows. Ayahs are places in the list of all 6,236. */
@Serializable
data class HifzSimilar(
    /** The pairs the reader mixes, the next to look at first. */
    val mixing: List<HifzMixedPair>,
    /** In mushaf order. */
    val surahs: List<HifzSimilarSurah>,
)

@Serializable
data class HifzMixedPair(
    val id: String,
    val first: Int,
    val second: Int,
    /** How the first of them begins; empty without the words of the Quran. */
    val phrase: String,
    /** Days until it comes back, 0 for today. */
    val days: Int,
)

@Serializable
data class HifzSimilarSurah(
    val surah: Int,
    val places: List<HifzSimilarPlace>,
)

/** An ayah of the surah, and the memorized ones like it. */
@Serializable
data class HifzSimilarPlace(
    val ayah: Int,
    val others: List<Int>,
    val phrase: String,
    /** The worst of its pairs. */
    val state: HifzPairState,
)

/** The similar passages with two places or more in what the reader memorized. [texts] is the whole Quran, or empty. */
fun hifzSimilar(
    record: HifzRecord,
    table: SimilarTable,
    texts: List<String>,
    today: Int,
    kept: Set<String> = emptySet(),
): HifzSimilar {
    val memorized = record.memorized
    val mixing = record.mixing(kept)
    val mixed = mixing.mapTo(mutableSetOf()) { it.id }
    val settled = record.pairs.filter { it.step >= PAIR_STEPS }.mapTo(mutableSetOf()) { it.id }

    fun SimilarCard?.phraseOf(ayah: AyahKey): String =
        texts
            .getOrNull(
                ayah.index,
            )?.let { this?.phrase(ayah, it) ?: it.split(' ').take(PHRASE).joinToString(" ") }
            .orEmpty()

    fun state(pairs: List<String>) =
        when {
            pairs.any { it in mixed } -> HifzPairState.MIXING
            pairs.any { it in settled } -> HifzPairState.SETTLED
            else -> HifzPairState.UNTESTED
        }
    val places =
        table.all.filter { it.telling }.flatMap { card ->
            card.places.map { it.ayah }.filter { it in memorized }.mapNotNull { ayah ->
                val others = card.others(ayah, memorized::contains).ifEmpty { return@mapNotNull null }
                val state = state(others.map { pairId(ayah, it) })
                ayah to HifzSimilarPlace(ayah.index, others.map { it.index }, card.phraseOf(ayah), state)
            }
        }
    return HifzSimilar(
        mixing =
            mixing
                .map { pair ->
                    val (first, second) = checkNotNull(pairOf(pair.id))
                    val card = table.pair(first, second) { texts.getOrNull(it.index) }
                    HifzMixedPair(pair.id, first.index, second.index, card.phraseOf(first), pair.daysLeft(today) ?: 0)
                }.sortedBy { it.days },
        surahs =
            places
                .groupBy({ it.first.surah }, { it.second })
                // An ayah has a row for each passage in it. Two cards can come to the same one once what is not
                // memorized is left out.
                .map { (surah, of) ->
                    val rows = of.distinctBy { Triple(it.ayah, it.others.toSet(), it.phrase) }
                    HifzSimilarSurah(surah, rows.sortedBy { it.ayah })
                }.sortedBy { it.surah },
    )
}

/**
 * [count] pairs of [surah] to ask about: those the reader mixes, then those never asked about, then the settled. By the
 * pairs and not by the pages of the surah, which it shares with others.
 */
fun HifzSimilar.pairsToAsk(
    surah: Int,
    count: Int,
    random: Random = Random.Default,
): List<String> {
    val mixed = mixing.mapTo(mutableSetOf()) { it.id }
    return surahs
        .filter { it.surah == surah }
        .flatMap { it.places }
        .flatMap { place -> place.others.map { pairId(ayahAt(place.ayah), ayahAt(it)) to place.state } }
        .shuffled(random)
        // The state of a place is the worst of its pairs: a pair not mixed may still stand in a place that is.
        .sortedBy { (id, state) ->
            if (id in mixed) {
                0
            } else if (state == HifzPairState.SETTLED) {
                2
            } else {
                1
            }
        }.map { it.first }
        .distinct()
        .take(count)
}

/** An ayah of a lesson, and the memorized ones it can be mixed with. */
data class LessonTwin(
    val ayah: AyahKey,
    val others: List<AyahKey>,
)

/** What of the lesson [items] resembles something the reader memorized before it, in mushaf order. */
fun lessonTwins(
    record: HifzRecord,
    table: SimilarTable,
    items: List<HifzItem>,
): List<LessonTwin> {
    val memorized = record.memorized
    val lesson =
        items.flatMap { item ->
            val surah = MushafUnits.of(item.unit)?.surah ?: return@flatMap emptyList()
            (item.from..item.to).map { AyahKey(surah, it) }
        }
    return lesson.mapNotNull { ayah ->
        val cards = table.of(ayah).filter { it.telling }
        val others = cards.flatMap { it.others(ayah, memorized::contains) }.distinct() - lesson.toSet()
        others.takeIf { it.isNotEmpty() }?.let { LessonTwin(ayah, it) }
    }
}

private const val PHRASE = 5

private val AyahKey.index get() = ayahIndex(surah, ayah)
