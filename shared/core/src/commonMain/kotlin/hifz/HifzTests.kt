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

/**
 * Up to [HifzRequest.count] questions, spread over the pages: they are split into as many stretches and each gives
 * one, so no juz is judged by one corner of it. [texts] are the ayahs of the whole Quran, in the script to show.
 * [HifzQuestionKind.SIMILAR] pairs come from [similar], the scholars' table, and by the wording where it has none.
 *
 * An [open][HifzRequest.open] test can end after any question, so its questions come in no order: in that of the Quran
 * it would only ever ask about the beginning. Once they are answered it goes on with another deck, for which [before]
 * are the questions so far: what they asked comes again only when nothing else is left.
 */
fun hifzDeck(
    record: HifzRecord,
    request: HifzRequest,
    texts: List<String>,
    random: Random = Random.Default,
    similar: SimilarTable? = null,
    before: List<HifzQuestion> = emptyList(),
): List<HifzQuestion> = Asker(record, request, texts, random, similar).deck(before)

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

    /** What gave no question once gives none again: looking for the only page end of a surah goes over it many times. */
    private val without = mutableSetOf<Pair<HifzQuestionKind, Int>>()
    private val others = mutableMapOf<Int, Int?>()
    private val copies by lazy { texts.groupingBy { it }.eachCount() }
    private val memorized = record.memorized
    private val twins = Twins(texts, similar, record, memorized)
    private val mixed =
        record.pairs
            .filter { it.unsettled }
            .flatMap { pairOf(it.id)?.toList().orEmpty() }
            .toSet()

    init {
        val parts = request.scope?.repaired()
        val units =
            parts?.resolved()
                ?: (request.firstPage..request.lastPage)
                    .flatMap(MushafUnits::ofPage)
        val known =
            units.mapNotNull { unit ->
                states[unit.id]?.let { ayahIndex(unit.surah, it.from)..ayahIndex(unit.surah, it.to) }
            }
        val whole = units.map { ayahIndex(it.surah, it.firstAyah)..ayahIndex(it.surah, it.lastAyah) }
        // Parts the reader chose or was offered are of what they know: a stranger to them is asked nothing.
        val around = if (parts == null) known.ifEmpty { whole }.flatten() else known.flatten()
        scope = around.toSet()
        val single = parts?.ayahs.orEmpty().toSet()
        ayahs = if (single.isEmpty()) around else around.filter { it in single }
    }

    /** One question a pair, about an ayah of it the reader memorized. */
    private fun paired(): List<HifzQuestion> =
        request.pairs.mapNotNull(::pairOf).map { pair ->
            val both = pair.toList().shuffled(random).sortedBy { it !in memorized }
            val (asked, other) = both.map { it.index }
            HifzQuestion(HifzQuestionKind.SIMILAR, other, asked, asked)
        }

    fun deck(before: List<HifzQuestion>): List<HifzQuestion> =
        when {
            request.pairs.isNotEmpty() || ayahs.isEmpty() -> paired()
            !request.open -> deck(request.count, mutableSetOf())
            else -> further(before).shuffled(random)
        }

    /**
     * What was not asked yet, then what was asked once, and so on: every ayah has its turn before any has another. The
     * one on the screen does not follow itself while there is another.
     */
    private fun further(before: List<HifzQuestion>): List<HifzQuestion> {
        val times = before.flatMap { it.about }.groupingBy { it }.eachCount()
        val last = before.lastOrNull()?.about.orEmpty()
        return (0..(times.values.maxOrNull() ?: 0))
            .firstNotNullOfOrNull { turn ->
                deck(OPEN_DECK, (times.filterValues { it > turn }.keys + last).toMutableSet()).ifEmpty { null }
            } ?: deck(1, mutableSetOf())
    }

    private fun deck(
        most: Int,
        asked: MutableSet<Int>,
    ): List<HifzQuestion> {
        val count = most.coerceIn(1, ayahs.size)
        val kinds = request.kinds.shuffled(random)
        return (0 until count).mapNotNull { n ->
            val stretch = ayahs.subList(ayahs.size * n / count, ayahs.size * (n + 1) / count)
            // A stretch without a question of this kind (no page ends in it) tries the others, then the whole.
            val turns = kinds.drop(n % kinds.size) + kinds.take(n % kinds.size)
            val question =
                turns.firstNotNullOfOrNull { ask(it, stretch, asked) }
                    ?: turns.firstNotNullOfOrNull { ask(it, ayahs, asked) }
            question?.also { asked += it.about }
        }
    }

    private fun ask(
        kind: HifzQuestionKind,
        from: List<Int>,
        asked: Set<Int>,
    ): HifzQuestion? =
        from
            .filter { it !in asked && kind to it !in without }
            // The lowest of random numbers, each divided by a weight, is a weighted choice.
            .map { it to -kotlin.math.ln(1 - random.nextDouble()) / weight(it) }
            .sortedBy { it.second }
            .asSequence()
            .mapNotNull { (ayah) -> question(kind, ayah).also { if (it == null) without += kind to ayah } }
            // Two can have the same ayah beside them: one whose other was not shown yet goes first.
            .run { firstOrNull { it.about.none(asked::contains) } ?: firstOrNull() }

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
                going(ayah)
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
                others.getOrPut(ayah) { twins.of(ayah) }?.let { HifzQuestion(kind, it, ayah, ayah) }
            }
        }
    }

    /** An ayah of one word is on the screen whole: there must be something after it to go on with. */
    private fun going(ayah: Int): HifzQuestion? =
        HifzQuestion(HifzQuestionKind.CONTINUE, ayah, ayah, reach(ayah))
            .takeIf { it.last > ayah || ' ' in texts[ayah].trim() }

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

/** The ayahs a question asks about: a similar one shows one and asks for the other. */
private val HifzQuestion.about: Set<Int> get() =
    if (kind ==
        HifzQuestionKind.SIMILAR
    ) {
        setOf(ayah, first)
    } else {
        setOf(ayah)
    }

/** The lines of the mushaf that the answer to a question fills. */
val HifzQuestion.lines: Int get() = (first..last).sumOf(::lines)

private fun lines(ayah: Int): Int = AllAyahs[ayah].let { MushafUnits.ofAyah(it).lines(it.ayah, it.ayah) }

private fun opensPage(
    unit: MushafUnit,
    key: AyahKey,
) = key.ayah == unit.firstAyah && MushafUnits.ofPage(unit.page).first().id == unit.id

private fun closesPage(
    unit: MushafUnit,
    key: AyahKey,
) = key.ayah == unit.lastAyah && unit.lastAyah < Surahs.all[unit.surah - 1].ayahCount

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

    /** The ayahs to go over again after a miss: where it went wrong, or where the answer begins when nobody knows. */
    val wrong: List<Int> get() = ayahs.ifEmpty { listOf(question.first) }
}

/**
 * The test to keep, from its answers. With [marking] a question starts at its share of 100 and loses marks. [name] is
 * what the reader called it, or what it was offered as.
 */
fun hifzTest(
    kind: HifzTestKind,
    request: HifzRequest,
    answers: List<HifzAnswer>,
    at: Long,
    today: Int,
    marking: HifzMarking? = null,
    name: String? = null,
): HifzTest {
    // In hundredths of a mark and times the number of questions, so that nothing is lost however many there are.
    val whole = HUNDRED * HUNDRED.toLong()
    val marks =
        answers.sumOf { answer ->
            val off = marking?.let { answer.prompts * it.prompt + answer.openings * it.opening } ?: 0
            when {
                answer.grade == HifzStrength.LOST -> 0
                marking != null -> (whole - off * answers.size).coerceAtLeast(0)
                answer.grade == HifzStrength.STRONG -> whole
                answer.grade == HifzStrength.FAIR -> whole / 2
                else -> 0
            }
        }
    val unit = HUNDRED.toLong() * answers.size.coerceAtLeast(1)
    val missed = answers.filter { it.missed }
    return HifzTest(
        at = at,
        day = today,
        kind = kind,
        firstPage = request.firstPage,
        lastPage = request.lastPage,
        asked = answers.size,
        right = answers.count { !it.missed },
        score = ((marks + unit / 2) / unit).toInt(),
        missed = missed.flatMap { it.wrong }.distinct().map { "${ayahAt(it)}" },
        name = name,
        scope = request.scope,
        held =
            answers
                .filter { !it.missed && request.scope?.ayahs?.isNotEmpty() == true }
                .map { "${ayahAt(it.question.first)}" }
                .distinct(),
        // Pairs are other ones each time.
        kinds = request.kinds.takeIf { request.pairs.isEmpty() }.orEmpty(),
        open = request.open,
    )
}

/**
 * How an answer went that [hints] words of it were told to the reader for, outside an exam, whatever they or the
 * microphone made of the rest: one word is a slip, more of them are no recall.
 */
fun hintedGrade(
    grade: HifzStrength,
    hints: Int,
): HifzStrength =
    when (hints) {
        0 -> grade
        1 -> minOf(grade, HifzStrength.FAIR)
        else -> minOf(grade, HifzStrength.WEAK)
    }

/**
 * The test before [test] that asked the same about the same parts, to set its score beside. An exam of five questions and
 * one of twenty are too different, but where a clock or the reader ended both, enough questions in each will do. Three
 * quick ones out of everything say nothing of the three before them, and a placement shows no score.
 */
fun List<HifzTest>.previous(test: HifzTest): HifzTest? =
    filter {
        it.at < test.at && it.kind == test.kind && it.parts == test.parts &&
            // Those from before the kinds were kept asked what every test of a juz, and every exam, does.
            (test.kind in ComparedKinds || (it.kinds.isNotEmpty() && it.kinds.toSet() == test.kinds.toSet())) &&
            it.kind !in LoneKinds && it.open == test.open &&
            (it.asked == test.asked || (test.open && minOf(it.asked, test.asked) >= TELLING_QUESTIONS))
    }.maxByOrNull { it.at }

/** What it was about in one way of saying it, whichever version of the apps or way of choosing it came from. */
private val HifzTest.parts: HifzScope
    get() {
        val parts = scope?.sorted() ?: surah?.let { HifzScope(surahs = listOf(it)) }
        val pages = if (parts == null) HifzPages(firstPage, lastPage) else parts.pages.singleOrNull()
        if (pages == null || parts?.copy(pages = emptyList())?.isEverything == false) return parts ?: HifzScope()
        val juz = (1..MushafUnits.JUZS).find { MushafUnits.pagesOfJuz(it) == pages.first..pages.last }
        return when {
            pages == HifzPages(1, Mushaf.PAGE_COUNT) -> HifzScope()
            juz != null -> HifzScope(juzs = listOf(juz))
            else -> HifzScope(pages = listOf(pages))
        }
    }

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
private val LoneKinds = setOf(HifzTestKind.QUICK, HifzTestKind.PLACEMENT)

/** Of a test that has no number of questions: a time in which few answer more. */
private const val OPEN_DECK = 30

/** From so many a share of right answers says something, however many there were. */
private const val TELLING_QUESTIONS = 5

private const val PLACEMENT_PASS = 8
private const val WEAK_WEIGHT = 3.0
private const val UNSURE_WEIGHT = 2.0
private const val ORDERED = 4
private const val CHOICES = 4
private const val TELLING_WORDS = 3
private const val HUNDRED = 100
