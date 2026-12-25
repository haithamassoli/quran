package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.mushaf.textWord

/** Where an entry of the table stands: some [words] of an ayah, numbered as the mushaf prints them, or all of it. */
data class SimilarPlace(
    val ayah: AyahKey,
    val words: IntRange?,
    /** The words some other place of the entry does not have. */
    val different: Set<Int> = emptySet(),
) {
    operator fun contains(word: WordRef) = word.ayah == ayah && (words == null || word.word in words)
}

/** What the scholars say of the places of an entry; blank where the table says nothing. */
data class SimilarNote(
    /** «الضابط»: how to tell the places apart. */
    val rule: String,
    /** «التوجيه»: why their wording differs. */
    val reason: String,
    /** The book [reason] comes from. */
    val reference: String,
)

/** Places that resemble each other, in the order of the table, and what is said of them. */
data class SimilarCard(
    val places: List<SimilarPlace>,
    val notes: List<SimilarNote>,
) {
    fun placeOf(ayah: AyahKey) = places.firstOrNull { it.ayah == ayah }

    /** 0 when [word] is one of those that tell its ayah apart here, 1 when it is only named, 2 when it is not. */
    fun distanceTo(word: WordRef): Int {
        val place = placeOf(word.ayah)
        return when {
            place == null || word !in place -> 2
            word.word in place.different -> 0
            else -> 1
        }
    }

    /** Of these two places alone, for what compares one with the other. */
    fun pair(
        first: AyahKey,
        second: AyahKey,
    ) = copy(places = listOfNotNull(placeOf(first), placeOf(second)))

    /** The places other than [here] that [known] holds: what a reader who memorized them can mix it with. */
    fun others(
        here: AyahKey,
        known: (AyahKey) -> Boolean,
    ): List<AyahKey> = places.map { it.ayah }.filter { it != here && known(it) }

    /** Few enough places to tell one from another; more of them are a phrase of the Quran. */
    val telling: Boolean get() = places.size in 2..MARKED_PLACES
}

/**
 * The scholars' table of similar passages, from the text of `similar.tsv` (tools/quran-data/similar.py): an entry per
 * line, with its places, «الضابط», «التوجيه» and its reference. A copy with the first two columns alone is enough for
 * [marks].
 *
 * The table often splits one resemblance into an entry for each word that differs. The entries that name the very same
 * ayahs are one card here, with a note for each: the reader compares two ayahs once, not four times.
 *
 * [SimilarPassages] finds more by the wording alone, for the ayahs the scholars left out.
 */
class SimilarTable(
    text: String,
) {
    private val entries =
        text
            .lineSequence()
            .filter { it.isNotEmpty() && !it.startsWith('#') }
            .map(::entry)
            .toList()

    private val cards: Map<AyahKey, List<SimilarCard>> by lazy {
        val merged = entries.groupBy { entry -> entry.places.mapTo(mutableSetOf()) { it.ayah } }.values.map(::merge)
        buildMap<AyahKey, MutableList<SimilarCard>> {
            for (card in merged) for (place in card.places) getOrPut(place.ayah) { mutableListOf() }.add(card)
        }.mapValues { (_, cards) -> cards.sortedBy { it.places.size } }
    }

    private val marked: Map<AyahKey, Set<Int>> by lazy { marked { true } }

    /** Every card once. */
    val all: List<SimilarCard> by lazy { cards.values.flatten().distinct() }

    /** The cards of [ayah], those of the fewest places first: the more places, the less they say of this one. */
    fun of(ayah: AyahKey): List<SimilarCard> = cards[ayah].orEmpty()

    /** The cards that tell the word apart, then the others that name it, then the rest of its ayah's. */
    fun of(word: WordRef): List<SimilarCard> = of(word.ayah).sortedBy { it.distanceTo(word) }

    /**
     * The words a page marks for a reader who wants to see its similar passages: those that tell [ayah] apart from up
     * to three others. An entry of more places is a phrase of the Quran rather than a place to confuse with another,
     * and marking the shared words too would mark a third of the mushaf.
     */
    fun marks(ayah: AyahKey): Set<Int> = marked[ayah].orEmpty()

    /**
     * [marks] for a reader who memorized what [known] holds: of the ayahs there alone, and only where another place of
     * the entry is there too. For the whole Quran at once, as a page asks for each of its words.
     */
    fun marked(known: (AyahKey) -> Boolean): Map<AyahKey, Set<Int>> =
        entries
            .flatMap { entry ->
                entry.places
                    .takeIf { it.size <= MARKED_PLACES }
                    .orEmpty()
                    .filter { known(it.ayah) }
                    .takeIf { it.size > 1 }
                    .orEmpty()
            }.groupingBy { it.ayah }
            .fold(emptySet()) { words, place -> words + place.different }

    /**
     * The two ayahs alone, [first] first, from the smallest card that tells them apart in the script of [text], or from
     * the smallest with both.
     */
    fun pair(
        first: AyahKey,
        second: AyahKey,
        text: (AyahKey) -> String?,
    ): SimilarCard? {
        val pairs = of(first).filter { it.placeOf(second) != null }.map { it.pair(first, second) }
        return pairs.firstOrNull { it.tellsApart(first, text) } ?: pairs.firstOrNull()
    }

    /** The card in which [word] tells its ayah apart from a few others: a reader who missed it may have mixed them. */
    fun confused(word: WordRef): SimilarCard? =
        of(word.ayah).firstOrNull { card ->
            card.telling && word.word in card.placeOf(word.ayah)?.different.orEmpty()
        }

    private fun merge(entries: List<Entry>): SimilarCard {
        val places =
            entries.first().places.map { place ->
                val same = entries.flatMap { entry -> entry.places.filter { it.ayah == place.ayah } }
                val words = same.map { it.words }
                val known = words.filterNotNull()
                SimilarPlace(
                    place.ayah,
                    if (known.size < words.size) null else known.minOf { it.first }..known.maxOf { it.last },
                    same.flatMapTo(mutableSetOf()) { it.different },
                )
            }
        // Entries can share their rule, which is said once.
        val said = mutableSetOf<String>()
        val notes = entries.map { it.note }.map { if (said.add(it.rule)) it else it.copy(rule = "") }
        return SimilarCard(places, notes.filter { it.rule.isNotEmpty() || it.reason.isNotEmpty() })
    }

    private class Entry(
        val places: List<SimilarPlace>,
        val note: SimilarNote,
    )

    private fun entry(line: String): Entry {
        val (places, rule, reason, reference) = (line.split('\t').drop(1) + NO_NOTE).take(NO_NOTE.size + 1)
        return Entry(places.split(',').map(::place), SimilarNote(rule, reason, reference))
    }

    /** `surah:ayah:first-last/word.word`; the ayah alone, the ayah with its words, or without different ones. */
    private fun place(text: String): SimilarPlace {
        val parts = text.substringBefore('/').split(':')
        val words = parts.getOrNull(2)?.split('-')?.map(String::toInt)
        val different = text.substringAfter('/', "").split('.').filter { it.isNotEmpty() }
        return SimilarPlace(
            AyahKey(parts[0].toInt(), parts[1].toInt()),
            words?.let { it.first()..it.last() },
            different.mapTo(mutableSetOf(), String::toInt),
        )
    }
}

/** The three columns a copy of the table may leave out. */
private val NO_NOTE = listOf("", "", "")

/** An entry of more places than this is a phrase of the Quran. */
private const val MARKED_PLACES = 4

/** A word of a [SimilarExcerpt]. */
data class ExcerptWord(
    val text: String,
    /** One of the words the table names, not of those shown around them. */
    val inside: Boolean,
    /** What tells the place apart. */
    val different: Boolean,
)

/** The words of a place with a few around them, so that a long ayah does not bury the ones that matter. */
data class SimilarExcerpt(
    val place: SimilarPlace,
    val words: List<ExcerptWord>,
    /** The ayah has words before these. */
    val cutBefore: Boolean,
    val cutAfter: Boolean,
)

/**
 * The excerpts of a card, [here] first where it is one of the places. The others are compared with the first, and the
 * first is told apart by every word that some other place does not have.
 *
 * @param text the ayah in the script to show, its words apart by single spaces; a place without one is left out.
 */
fun SimilarCard.excerpts(
    here: AyahKey?,
    text: (AyahKey) -> String?,
): List<SimilarExcerpt> {
    val ordered = places.sortedBy { if (it.ayah == here) 0 else 1 }
    val passages = ordered.mapNotNull { place -> text(place.ayah)?.let { Passage(place, it.split(' ')) } }
    val first = passages.firstOrNull() ?: return emptyList()
    val differs = MutableList(first.inside.size) { false }
    val others =
        passages.drop(1).map { passage ->
            val diff = comparePassages(first.inside.joinToString(" "), passage.inside.joinToString(" "))
            diff.first.forEachIndexed { index, word -> if (word.different) differs[index] = true }
            passage.excerpt(diff.second.map { it.different })
        }
    return listOf(first.excerpt(differs)) + others
}

/** Whether some word sets [here] apart from the other places: what a question on them hides. */
fun SimilarCard.tellsApart(
    here: AyahKey,
    text: (AyahKey) -> String?,
): Boolean =
    excerpts(here, text)
        .firstOrNull()
        ?.words
        .orEmpty()
        .any { it.different }

/** An ayah up to where it leaves the one like it, for a question that asks to go on from there. */
data class SimilarCue(
    /** From the start of the ayah, or after «…» when that is too far back to read. */
    val text: String,
    /** The ayah before the one asked about, where its surah has these words twice and its name would not tell which. */
    val before: AyahKey?,
)

/**
 * The words of [here] up to where the two places of a pair part. `null` when there is no asking so: fewer than two
 * words are shared, one place ends where the other goes on, or nothing says which ayah is meant.
 *
 * @param text any ayah of the Quran, its words apart by single spaces.
 */
fun SimilarCard.cue(
    here: AyahKey,
    text: (AyahKey) -> String?,
): SimilarCue? {
    val passages = places.mapNotNull { place -> text(place.ayah)?.let { Passage(place, it.split(' ')) } }
    val (asked, other) = passages.sortedBy { it.place.ayah != here }.takeIf { it.size > 1 } ?: return null
    // By their spelling, as they are compared; and in both, as a word the other place has besides parts them too.
    val shared =
        asked.inside
            .zip(other.inside)
            .takeWhile { (a, b) -> spelling(a) == spelling(b) }
            .size
    return asked.takeIf { shared in 2..<minOf(it.inside.size, other.inside.size) }?.cue(shared, text)
}

private fun Passage.cue(
    shared: Int,
    text: (AyahKey) -> String?,
): SimilarCue? {
    val here = place.ayah
    val words = upTo(shared)
    val spelled = words.spelled()
    val rivals = ayahsOf(here.surah).filter { it != here && spelled in text(it)?.split(' ').orEmpty().spelled() }
    val before = here.previous()
    val cue = (if (startsLate) "… " else "") + words.joinToString(" ")
    return when {
        rivals.isEmpty() -> SimilarCue(cue, before = null)
        before == null || rivals.any { it.previous()?.let(text) == text(before) } -> null
        else -> SimilarCue(cue, before)
    }
}

/** With a space on both sides, so that one is only found in another as whole words; a mark of its own is no word. */
private fun List<String>.spelled() = map(::spelling).filter { it.isNotEmpty() }.joinToString(" ", " ", " ")

private fun ayahsOf(surah: Int) = generateSequence(AyahKey(surah, 1)) { AyahKey.of(surah, it.ayah + 1) }.toList()

private fun AyahKey.previous() = AyahKey.of(surah, ayah - 1)

/** The first words of [here] in the card: what a list names it by. */
fun SimilarCard.phrase(
    here: AyahKey,
    text: String,
): String? = placeOf(here)?.let { place -> Passage(place, text.split(' ')).inside.take(PHRASE_WORDS).joinToString(" ") }

private const val PHRASE_WORDS = 5

private class Passage(
    val place: SimilarPlace,
    val tokens: List<String>,
) {
    private val range =
        place.words?.let { it.first.token().coerceIn(tokens.indices)..it.last.token().coerceIn(tokens.indices) }
            ?: tokens.indices
    val inside = tokens.slice(range)

    private fun Int.token() = WordRef(place.ayah, this).textWord - 1

    /** The passage is too far into the ayah to show all of what is before it. */
    val startsLate = range.first > LEAD

    /** The ayah up to the first [shared] words of the passage. */
    fun upTo(shared: Int) = tokens.subList(if (startsLate) range.first - AROUND else 0, range.first + shared)

    fun excerpt(different: List<Boolean>): SimilarExcerpt {
        // Cutting a word or two off an ayah would save no room.
        val from = (range.first - AROUND).takeIf { it > LEFT_OUT } ?: 0
        val to = (range.last + AROUND).takeIf { it < tokens.lastIndex - LEFT_OUT } ?: tokens.lastIndex
        val words =
            (from..to).map { index ->
                ExcerptWord(tokens[index], index in range, different.getOrElse(index - range.first) { false })
            }
        return SimilarExcerpt(place, words, cutBefore = from > 0, cutAfter = to < tokens.lastIndex)
    }

    private companion object {
        const val AROUND = 4
        const val LEFT_OUT = 2

        /** A question shows no more of the ayah than this before what the two share. */
        const val LEAD = 12
    }
}
