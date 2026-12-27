package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.practice.QuizPartners
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.search.repeatsOf
import com.haithamassoli.aywabayan.core.search.tellsApart
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** What a question asks for. Every word shown is the Quran's own, in its place: a wrong choice is a real one elsewhere. */
@Serializable
enum class HifzQuestionKind {
    /** Go on from this ayah for [HifzRequest.lines] lines: recall that does not lean on the start of the surah. */
    @SerialName("continue")
    CONTINUE,

    /** The rest of an ayah from its first word. */
    @SerialName("complete")
    COMPLETE,

    /** The ayah before: a chain that only runs forward. */
    @SerialName("previous")
    PREVIOUS,

    /** The first ayah of a page, by its number. */
    @SerialName("first")
    FIRST,

    /** From the last ayah of a page into the next. */
    @SerialName("join")
    JOIN,

    /** From the last ayah of a surah into the next. */
    @SerialName("surahs")
    SURAHS,

    /** Four ayahs to put in order. */
    @SerialName("order")
    ORDER,

    /** Which surah an ayah is in. */
    @SerialName("place")
    PLACE,

    /** An ayah and another like it, side by side with the words that differ hidden. */
    @SerialName("similar")
    SIMILAR,
}

/** Ayahs are places in the list of all 6,236. */
@Serializable
data class HifzQuestion(
    val kind: HifzQuestionKind,
    val ayah: Int,
    /** The ayahs of the answer, first and last. */
    val first: Int,
    val last: Int,
    /** [HifzQuestionKind.ORDER]: the ayahs, shuffled. [HifzQuestionKind.PLACE]: the surahs to choose from. */
    val options: List<Int> = emptyList(),
)

@Serializable
data class HifzRequest(
    /** Pages to ask about. What of them is memorized is asked, or all of them when nothing is. */
    val firstPage: Int,
    val lastPage: Int,
    val kinds: List<HifzQuestionKind>,
    val count: Int,
    /** How much to recite from a [HifzQuestionKind.CONTINUE]. */
    val lines: Int = 3,
    /** Ask more about what is weak or long unrecited. An exam does not. */
    val leaning: Boolean = true,
    /** The similar ayahs to ask about, by [pairId], and nothing else; [count], the pages and [kinds] say nothing then. */
    val pairs: List<String> = emptyList(),
    /** Ask about this surah alone: it can begin or end within a page of the range. */
    val surah: Int? = null,
)

/** «اختبار سريع»: three questions out of all that is memorized, each answered in a few words or lines. */
fun quickRequest(): HifzRequest =
    HifzRequest(1, Mushaf.PAGE_COUNT, listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.COMPLETE), QUICK_QUESTIONS)

fun juzRequest(juz: Int): HifzRequest {
    val pages = MushafUnits.pagesOfJuz(juz)
    val kinds = listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.PREVIOUS, HifzQuestionKind.JOIN)
    return HifzRequest(pages.first, pages.last, kinds, JUZ_QUESTIONS)
}

/** Without [HifzQuestionKind.JOIN]: many surahs end before a page does. */
fun surahRequest(surah: Int): HifzRequest {
    val units = MushafUnits.ofSurah(surah)
    val kinds = listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.COMPLETE, HifzQuestionKind.PREVIOUS)
    return HifzRequest(units.first().page, units.last().page, kinds, SURAH_QUESTIONS, surah = surah)
}

/**
 * Up to [HifzRequest.count] questions, spread over the pages: they are split into as many stretches and each gives
 * one, so no juz is judged by one corner of it. [texts] are the ayahs of the whole Quran, in the script to show.
 * [HifzQuestionKind.SIMILAR] pairs come from [similar], the scholars' table, and by the wording where it has none.
 */
fun hifzDeck(
    record: HifzRecord,
    request: HifzRequest,
    texts: List<String>,
    random: Random = Random.Default,
    similar: SimilarTable? = null,
): List<HifzQuestion> = Asker(record, request, texts, random, similar).deck()

private class Asker(
    record: HifzRecord,
    private val request: HifzRequest,
    private val texts: List<String>,
    private val random: Random,
    similar: SimilarTable?,
) {
    private val states = record.units.associateBy { it.id }
    private val ayahs: List<Int>
    private val scope: Set<Int>
    private val copies by lazy { texts.groupingBy { it }.eachCount() }
    private val memorized = record.memorized
    private val twins = Twins(texts, similar, record, memorized)
    private val mixed =
        record.pairs
            .filter { it.unsettled }
            .flatMap { pairOf(it.id)?.toList().orEmpty() }
            .toSet()

    init {
        val units =
            (request.firstPage..request.lastPage)
                .flatMap(MushafUnits::ofPage)
                .filter { request.surah == null || it.surah == request.surah }
        val known =
            units.mapNotNull { unit ->
                states[unit.id]?.let { ayahIndex(unit.surah, it.from)..ayahIndex(unit.surah, it.to) }
            }
        val whole = units.map { ayahIndex(it.surah, it.firstAyah)..ayahIndex(it.surah, it.lastAyah) }
        ayahs = known.ifEmpty { whole }.flatten()
        scope = ayahs.toSet()
    }

    /** One question a pair, about an ayah of it the reader memorized. */
    private fun paired(): List<HifzQuestion> =
        request.pairs.mapNotNull(::pairOf).map { pair ->
            val both = pair.toList().shuffled(random).sortedBy { it !in memorized }
            val (asked, other) = both.map { it.index }
            HifzQuestion(HifzQuestionKind.SIMILAR, other, asked, asked)
        }

    fun deck(): List<HifzQuestion> {
        if (request.pairs.isNotEmpty() || ayahs.isEmpty()) return paired()
        val count = request.count.coerceIn(1, ayahs.size)
        val kinds = request.kinds.shuffled(random)
        val asked = mutableSetOf<Int>()
        return (0 until count).mapNotNull { n ->
            val stretch = ayahs.subList(ayahs.size * n / count, ayahs.size * (n + 1) / count)
            // A stretch without a question of this kind (no page ends in it) tries the others, then the whole.
            val turns = kinds.drop(n % kinds.size) + kinds.take(n % kinds.size)
            val question =
                turns.firstNotNullOfOrNull { ask(it, stretch, asked) }
                    ?: turns.firstNotNullOfOrNull { ask(it, ayahs, asked) }
            question?.also {
                asked += it.ayah
                if (it.kind == HifzQuestionKind.SIMILAR) asked += it.first
            }
        }
    }

    private fun ask(
        kind: HifzQuestionKind,
        from: List<Int>,
        asked: Set<Int>,
    ): HifzQuestion? =
        from
            .filter { it !in asked }
            // The lowest of random numbers, each divided by a weight, is a weighted choice.
            .map { it to -kotlin.math.ln(1 - random.nextDouble()) / weight(it) }
            .sortedBy { it.second }
            .take(TRIES)
            .firstNotNullOfOrNull { question(kind, it.first) }

    private fun weight(ayah: Int): Double {
        val state = states[MushafUnits.ofAyah(AllAyahs[ayah]).id]?.state
        return when {
            !request.leaning || state == null -> 1.0
            state.weak > 0 || AllAyahs[ayah] in mixed -> WEAK_WEIGHT
            state.last == null || state.strength == HifzStrength.FAIR -> UNSURE_WEIGHT
            else -> 1.0
        }
    }

    private fun question(
        kind: HifzQuestionKind,
        ayah: Int,
    ): HifzQuestion? {
        val key = AllAyahs[ayah]
        val unit = MushafUnits.ofAyah(key)
        val next = (ayah + 1).takeIf { it in scope }
        return when (kind) {
            HifzQuestionKind.CONTINUE -> {
                HifzQuestion(kind, ayah, ayah, reach(ayah)).takeIf { ' ' in texts[ayah].trim() }
            }

            HifzQuestionKind.COMPLETE -> {
                HifzQuestion(kind, ayah, ayah, ayah).takeIf { ' ' in texts[ayah].trim() }
            }

            HifzQuestionKind.PREVIOUS -> {
                HifzQuestion(kind, ayah, ayah - 1, ayah - 1).takeIf {
                    key.ayah > 1 &&
                        ayah - 1 in scope
                }
            }

            HifzQuestionKind.FIRST -> {
                HifzQuestion(kind, ayah, ayah, ayah).takeIf { opensPage(unit, key) }
            }

            HifzQuestionKind.JOIN -> {
                next?.let { HifzQuestion(kind, ayah, it, it) }?.takeIf { closesPage(unit, key) }
            }

            HifzQuestionKind.SURAHS -> {
                next?.let { HifzQuestion(kind, ayah, it, it) }?.takeIf {
                    AllAyahs[it.first].ayah ==
                        1
                }
            }

            HifzQuestionKind.ORDER -> {
                order(ayah)
            }

            HifzQuestionKind.PLACE -> {
                place(ayah)
            }

            HifzQuestionKind.SIMILAR -> {
                // The other one is shown and this one asked for, so that a miss is kept where it is memorized.
                twins.of(ayah)?.let { HifzQuestion(kind, it, ayah, ayah) }
            }
        }
    }

    /** The last ayah to recite from [ayah]: it fills the lines, without leaving what is asked about. */
    private fun reach(ayah: Int): Int {
        var last = ayah
        var lines = lines(ayah)
        while (lines < request.lines && last + 1 in scope && AllAyahs[last + 1].ayah != 1) {
            last++
            lines += lines(last)
        }
        return last
    }

    private fun lines(ayah: Int): Int = AllAyahs[ayah].let { MushafUnits.ofAyah(it).lines(it.ayah, it.ayah) }

    private fun opensPage(
        unit: MushafUnit,
        key: AyahKey,
    ) = key.ayah == unit.firstAyah && MushafUnits.ofPage(unit.page).first().id == unit.id

    private fun closesPage(
        unit: MushafUnit,
        key: AyahKey,
    ) = key.ayah == unit.lastAyah && unit.lastAyah < Surahs.all[unit.surah - 1].ayahCount

    private fun order(ayah: Int): HifzQuestion? {
        val group = (ayah until ayah + ORDERED).toList()
        val together = group.all { it in scope } && AllAyahs[group.last()].surah == AllAyahs[ayah].surah
        // Two that read the same have no order between them.
        if (!together || group.map { texts[it] }.distinct().size < ORDERED) return null
        val shuffled = generateSequence { group.shuffled(random) }.first { it != group }
        return HifzQuestion(HifzQuestionKind.ORDER, ayah, group.first(), group.last(), shuffled)
    }

    private fun place(ayah: Int): HifzQuestion? {
        val surah = AllAyahs[ayah].surah
        val telling = copies[texts[ayah]] == 1 && texts[ayah].trim().count { it == ' ' } >= TELLING_WORDS
        // Two can read the same and be marked otherwise: either surah would be right.
        if (!telling || repeatsOf(ayah, texts).isNotEmpty()) return null
        // The surahs the reader knows are the ones to tell apart; its neighbours when there are too few.
        val known = ayahs.mapTo(mutableSetOf()) { AllAyahs[it].surah }.minus(surah).shuffled(random)
        val near =
            Surahs.all
                .map { it.number }
                .minus(surah)
                .sortedBy { kotlin.math.abs(it - surah) }
        val others = (known + near).distinct().take(CHOICES - 1)
        return HifzQuestion(HifzQuestionKind.PLACE, ayah, ayah, ayah, (others + surah).shuffled(random))
    }
}

/**
 * Which ayah a [HifzQuestionKind.SIMILAR] question sets beside another: a memorized one, as nobody can be asked to tell
 * apart what they never memorized. Of a reader who memorized nothing any will do.
 */
private class Twins(
    private val texts: List<String>,
    private val similar: SimilarTable?,
    record: HifzRecord,
    private val memorized: MemorizedAyahs,
) {
    private val partners by lazy { QuizPartners(texts) }
    private val asked = record.pairs.associateBy { it.id }

    fun of(ayah: Int): Int? = tabled(AllAyahs[ayah]) ?: partners.of(ayah)?.takeIf { asks(AllAyahs[it]) }

    private fun asks(ayah: AyahKey) = memorized.isEmpty || ayah in memorized

    /** A pair the reader mixes before one never asked about, and that before one they know. */
    private fun rank(
        ayah: AyahKey,
        other: AyahKey,
    ): Int {
        val pair = asked[pairId(ayah, other)]
        return when {
            pair == null || (pair.kept && pair.step < PAIR_STEPS) -> 1
            pair.unsettled -> 0
            else -> 2
        }
    }

    /**
     * The other ayah of the smallest card that sets [ayah] apart by some word. A card of many places is no pair to
     * choose between, and two that read the same leave nothing to hide.
     */
    private fun tabled(ayah: AyahKey): Int? =
        similar
            ?.of(ayah)
            .orEmpty()
            .filter { it.places.size <= CHOICES }
            .flatMap { card -> card.others(ayah, ::asks).map { it to card.pair(ayah, it) } }
            .sortedBy { (other) -> rank(ayah, other) }
            .firstOrNull { (_, pair) -> pair.tellsApart(ayah) { texts[it.index] } }
            ?.let { (other) -> other.index }
}

/** The marks an exam takes off, in hundredths of a mark. */
@Serializable
data class HifzMarking(
    /** The reader was told there is a mistake and corrected it. */
    val prompt: Int = 50,
    /** The reader had to be told the words. */
    val opening: Int = 100,
)

/** What came of a question. Outside an exam only [grade] counts. */
@Serializable
data class HifzAnswer(
    val question: HifzQuestion,
    val grade: HifzStrength,
    val prompts: Int = 0,
    val openings: Int = 0,
    /** Where it went wrong, when the microphone heard it ([HifzHeard.ayahs]). An answer can run into the next page. */
    val ayahs: List<Int> = emptyList(),
) {
    /** The reader did not know it, or was told it: what to go over again. */
    val missed: Boolean get() = grade <= HifzStrength.WEAK || openings > 0
}

/** The test to keep, from its answers. With [marking] a question starts at its share of 100 and loses marks. */
fun hifzTest(
    kind: HifzTestKind,
    request: HifzRequest,
    answers: List<HifzAnswer>,
    at: Long,
    today: Int,
    marking: HifzMarking? = null,
): HifzTest {
    val share = HUNDRED * HUNDRED / answers.size.coerceAtLeast(1)
    val marks =
        answers.sumOf { answer ->
            when {
                answer.grade == HifzStrength.LOST -> {
                    0
                }

                marking != null -> {
                    (share - answer.prompts * marking.prompt - answer.openings * marking.opening)
                        .coerceAtLeast(
                            0,
                        )
                }

                answer.grade == HifzStrength.STRONG -> {
                    share
                }

                answer.grade == HifzStrength.FAIR -> {
                    share / 2
                }

                else -> {
                    0
                }
            }
        }
    val missed = answers.filter { it.missed }
    return HifzTest(
        at = at,
        day = today,
        kind = kind,
        firstPage = request.firstPage,
        lastPage = request.lastPage,
        asked = answers.size,
        right = answers.count { !it.missed },
        score = (marks + HUNDRED / 2) / HUNDRED,
        missed =
            missed
                .flatMap {
                    it.ayahs.ifEmpty {
                        listOf(
                            it.question.first,
                        )
                    }
                }.distinct()
                .map { AllAyahs[it].toString() },
        surah = request.surah,
    )
}

/**
 * The test before [test] that asked about the same thing, to set its score beside. Three quick questions out of
 * everything, or a practice of chosen kinds, are too different from one time to the next, and so are an exam of five and
 * one of twenty.
 */
fun List<HifzTest>.previous(test: HifzTest): HifzTest? =
    filter {
        test.kind in ComparedKinds && it.kind == test.kind && it.at < test.at &&
            it.firstPage == test.firstPage && it.lastPage == test.lastPage && it.surah == test.surah &&
            it.asked == test.asked
    }.maxByOrNull { it.at }

/**
 * What [right] of [asked] questions about a juz say of it, or `null` when more must be asked: five questions, and five
 * more when they do not settle it. It passes a juz known at 90% 94 times in 100 and one known at 60% 19 times, so it
 * tells strong from weak; it is no percentage.
 */
fun placement(
    right: Int,
    asked: Int,
): HifzStrength? =
    when {
        asked < PLACEMENT_ROUND -> null
        asked == PLACEMENT_ROUND && right == PLACEMENT_ROUND -> HifzStrength.STRONG
        right <= 2 -> if (right == 0) HifzStrength.LOST else HifzStrength.WEAK
        asked < 2 * PLACEMENT_ROUND -> null
        right >= PLACEMENT_PASS -> HifzStrength.STRONG
        right * 2 >= asked -> HifzStrength.FAIR
        else -> HifzStrength.WEAK
    }

/** [deck] as two rounds, each spread over the whole of it: a placement may end after the first. */
fun placementRounds(deck: List<HifzQuestion>): List<HifzQuestion> =
    deck.filterIndexed { at, _ -> at % 2 == 0 } + deck.filterIndexed { at, _ -> at % 2 == 1 }

const val PLACEMENT_ROUND = 5
private val ComparedKinds = setOf(HifzTestKind.JUZ, HifzTestKind.EXAM)
private const val QUICK_QUESTIONS = 3

/** «سؤال من كل ربع»: a juz has eight. */
private const val JUZ_QUESTIONS = 8
private const val SURAH_QUESTIONS = 5
private const val PLACEMENT_PASS = 8
private const val TRIES = 40
private const val WEAK_WEIGHT = 3.0
private const val UNSURE_WEIGHT = 2.0
private const val ORDERED = 4
private const val CHOICES = 4
private const val TELLING_WORDS = 3
private const val HUNDRED = 100
