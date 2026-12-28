@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.MemorizedAyahs
import com.haithamassoli.aywabayan.core.hifz.ayahAt
import com.haithamassoli.aywabayan.core.hifz.index
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.HeardStretch
import com.haithamassoli.aywabayan.core.practice.SimilarSlip
import com.haithamassoli.aywabayan.core.practice.similarSlips
import com.haithamassoli.aywabayan.core.search.SimilarCard
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.search.cue
import com.haithamassoli.aywabayan.core.search.excerpts
import com.haithamassoli.aywabayan.core.search.alsoBegins as beginsElsewhere
import com.haithamassoli.aywabayan.core.search.readsLike as readsAlike
import com.haithamassoli.aywabayan.core.search.repeatsOf as repeats

/** «الضابط», «التوجيه» and the book of the second; empty where the table says nothing. */
@JsExport
class SimilarNoteInfo internal constructor(
    val rule: String,
    val reason: String,
    val reference: String,
)

@JsExport
class SimilarWord internal constructor(
    val text: String,
    /** One of the words that resemble, not of those shown around them. */
    val inside: Boolean,
    /** What tells the place apart. */
    val different: Boolean,
)

/** The words of a place with a few around them; cut where the ayah has more. */
@JsExport
class SimilarExcerptInfo internal constructor(
    val surah: Int,
    val ayah: Int,
    val words: Array<SimilarWord>,
    val cutBefore: Boolean,
    val cutAfter: Boolean,
)

@JsExport
class SimilarCardInfo internal constructor(
    val places: Array<SimilarExcerptInfo>,
    val notes: Array<SimilarNoteInfo>,
    /** No other card is closer to the word that was asked about. */
    val closest: Boolean,
)

/** An ayah up to where it parts from the one like it; [before] is shown first where the surah would not tell which. */
@JsExport
class SimilarCueInfo internal constructor(
    val text: String,
    val before: Int?,
)

/** A place mixed with another: [to] is where the voice went on, an ayah's index, or `null` when a word was missed. */
@JsExport
class SimilarSlipInfo internal constructor(
    val from: Int,
    val to: Int?,
    val card: SimilarCardInfo,
    internal val slip: SimilarSlip,
)

/**
 * The scholars' table, from the text of `similar.tsv`. Its first two columns are enough for [marks]. Ayahs go by their
 * index in the whole Quran, from zero, and words by `surah:ayah:word`, as the page prints them.
 *
 * `text` gives the ayah at an index in the script to show.
 */
@JsExport
class SimilarBook(
    text: String,
) {
    internal val table = SimilarTable(text)
    private var within: Pair<MemorizedAyahs, SimilarMarks>? = null

    /**
     * Kept until other ayahs are memorized: each grade makes a new record, and this goes over the whole table. The
     * lambda is no `memorized::contains`: that is code of the memorization, all of which would come with the table.
     */
    internal fun marksWithin(memorized: MemorizedAyahs): SimilarMarks =
        within?.takeIf { it.first == memorized }?.second
            ?: SimilarMarks(table.marked { it in memorized }).also { within = memorized to it }

    /** The words of the ayah that a page underlines. */
    fun marks(
        surah: Int,
        ayah: Int,
    ): Array<Int> =
        AyahKey
            .of(surah, ayah)
            ?.let(table::marks)
            .orEmpty()
            .toTypedArray()

    /** The cards of an ayah, the closest first; those of its [word] before them when one was chosen. */
    fun cards(
        ayah: Int,
        word: Int?,
        text: (Int) -> String?,
    ): Array<SimilarCardInfo> {
        val key = ayahAt(ayah)
        val cards = if (word == null) table.of(key) else table.of(WordRef(key, word))
        val near = word?.let { cards.firstOrNull()?.distanceTo(WordRef(key, it)) }
        return cards
            .map { it.info(key, text, closest = word != null && it.distanceTo(WordRef(key, word)) == near) }
            .toTypedArray()
    }

    /** The two ayahs alone, [first] first, from the closest card that tells them apart, or `null` without one of both. */
    fun pair(
        first: Int,
        second: Int,
        text: (Int) -> String?,
    ): SimilarCardInfo? {
        val (here, other) = ayahAt(first) to ayahAt(second)
        return table.pair(here, other) { text(it.index) }?.info(here, text)
    }

    /** [first] up to where [second] parts from it, to go on from; `null` when there is no asking so. */
    fun cue(
        first: Int,
        second: Int,
        text: (Int) -> String?,
    ): SimilarCueInfo? {
        val (here, other) = ayahAt(first) to ayahAt(second)
        val cue = table.pair(here, other) { text(it.index) }?.cue(here) { text(it.index) }
        return cue?.let { SimilarCueInfo(it.text, it.before?.index) }
    }

    /** `similarSlips`: [heard] has the first and last word of each stretch, one after the other. */
    fun slips(
        heard: Array<String>,
        withdrawn: Array<String>,
        missed: Array<String>,
        text: (Int) -> String?,
    ): Array<SimilarSlipInfo> =
        similarSlips(
            table,
            heard.toList().chunked(2) { (first, last) -> HeardStretch(word(first), word(last)) },
            withdrawn.mapTo(mutableSetOf(), ::word),
            missed.map(::word),
        ).map { SimilarSlipInfo(it.from.index, it.to?.index, it.card.info(it.from, text), it) }.toTypedArray()
}

/** Whether two ayahs are the same to a reader, whatever pause or hizb mark one of them has. */
@JsExport
fun readsLike(
    first: String,
    second: String,
): Boolean = readsAlike(first, second)

/** The other places of [texts] that read like the one at [index]. */
@JsExport
fun repeatsOf(
    index: Int,
    texts: Array<String>,
): Array<Int> = repeats(index, texts.asList()).toTypedArray()

/** Whether another of [texts] than the one at [index] begins with the words [shown] of it. */
@JsExport
fun alsoBegins(
    index: Int,
    shown: String,
    texts: Array<String>,
): Boolean = beginsElsewhere(index, shown, texts.asList())

private fun word(key: String) =
    key.split(':').map(String::toInt).let { (surah, ayah, word) -> WordRef(AyahKey(surah, ayah), word) }

private fun SimilarCard.info(
    here: AyahKey,
    text: (Int) -> String?,
    closest: Boolean = false,
) = SimilarCardInfo(
    excerpts(here) { text(it.index) }
        .map { excerpt ->
            SimilarExcerptInfo(
                excerpt.place.ayah.surah,
                excerpt.place.ayah.ayah,
                excerpt.words.map { SimilarWord(it.text, it.inside, it.different) }.toTypedArray(),
                excerpt.cutBefore,
                excerpt.cutAfter,
            )
        }.toTypedArray(),
    notes.map { SimilarNoteInfo(it.rule, it.reason, it.reference) }.toTypedArray(),
    closest,
)
