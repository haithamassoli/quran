package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzPart
import com.haithamassoli.aywabayan.core.hifz.HifzReason
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.hifzGrade
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.coversPage

/** A part of the mushaf a take heard all of. */
internal data class HeardPart(
    val unit: Int,
    val from: Int,
    val to: Int,
    /** The words of [from] to [to], with the line of each. */
    private val words: Map<WordRef, Int>,
    /** It is in the record, or a lesson of today: what else was recited is added only when the reader says so. */
    val known: Boolean,
) {
    /**
     * The recitation as the record counts it. [faulty] are words left out, changed or uncovered; a note on how a word
     * was pronounced says nothing of the memory. [grade] is the reader's own word, when it differs.
     */
    fun recitation(
        at: Long,
        faulty: Set<WordRef>,
        grade: HifzStrength?,
    ): HifzRecitation {
        val wrong = words.filterKeys { it in faulty }
        val faults = wrong.values.distinct().size
        val lines = MushafUnits.all[unit].lines(from, to)
        return HifzRecitation(
            unit = unit,
            at = at,
            grade = grade ?: hifzGrade(faults, lines),
            faults = faults,
            ayahs =
                wrong.keys
                    .map { it.ayah.ayah }
                    .distinct()
                    .sorted(),
            from = from,
            to = to,
        )
    }

    val item: HifzItem get() = HifzItem(unit, from, to, HifzPart.ROUND, HifzReason.UNTESTED)
}

/**
 * The parts of [page] a take covered. For each surah of it: what the reader knows of it with today's lesson, then
 * each of them alone, then all of it. Half a page is no recitation of the page.
 */
internal fun HifzRecord.heardOn(
    page: MushafPage,
    reached: (WordRef) -> Boolean,
): List<HeardPart> {
    val words = page.lines.flatMap { line -> line.words.map { it.word to line.number } }
    return MushafUnits.ofPage(page.number).mapNotNull { unit ->
        val known = units.firstOrNull { it.id == unit.id }?.let { it.from..it.to }
        val asked =
            day
                ?.items
                .orEmpty()
                .filter { it.unit == unit.id }
                .map { it.from..it.to }
        val counted = (asked + listOfNotNull(known)).distinct()
        val joined = counted.takeIf { it.size > 1 }?.let { all -> all.minOf { it.first }..all.maxOf { it.last } }
        val ranges =
            (listOfNotNull(joined) + counted.sortedByDescending { it.last - it.first }).map { it to true } +
                (unit.ayahs to false)
        ranges.firstNotNullOfOrNull { (ayahs, inRecord) ->
            val part = words.filter { (word, _) -> word.ayah.surah == unit.surah && word.ayah.ayah in ayahs }
            HeardPart(unit.id, ayahs.first, ayahs.last, part.toMap(), inRecord)
                .takeIf { coversPage(part.map { (word, _) -> reached(word) }) }
        }
    }
}
