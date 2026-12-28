package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzExaminer
import com.haithamassoli.aywabayan.core.hifz.HifzMarking
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.HifzSavedTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.PLACEMENT_ROUND
import com.haithamassoli.aywabayan.core.hifz.answeredPairs
import com.haithamassoli.aywabayan.core.hifz.hifzTest
import com.haithamassoli.aywabayan.core.hifz.juzRequest
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.hifz.pairId
import com.haithamassoli.aywabayan.core.hifz.placement
import com.haithamassoli.aywabayan.core.hifz.quickRequest
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.serialization.Serializable

/** A test to take, kept in the back stack. [marking] makes it an exam, which counts prompts instead of a grade. */
@Serializable
internal data class HifzTestSpec(
    val kind: HifzTestKind,
    val request: HifzRequest,
    val marking: HifzMarking? = null,
    /** Without one the reader recites to the microphone or grades themselves, as they like at each question. */
    val examiner: HifzExaminer? = null,
    /** «أعد ما فاتك»: the questions missed, asked again. It is practice, and the record keeps nothing of it. */
    val again: List<HifzQuestion> = emptyList(),
    /** How often it was taken or its questions asked again: it would be the same screen, already at its result. */
    val round: Int = 0,
    /** What the reader called it, or the title of the card it was offered on. */
    val name: String? = null,
    /** «تجربة لا تُسجَّل»: nothing is written of it. */
    val recorded: Boolean = true,
)

/** The questions missed in this test, to go over at once; `null` when none was. */
internal fun HifzTestSpec.retry(run: HifzTestRun): HifzTestSpec? {
    val missed = run.answers.filter { it.missed }.map { it.question }
    if (missed.isEmpty() || kind == HifzTestKind.PLACEMENT) return null
    return copy(marking = null, examiner = null, again = missed, round = round + 1)
}

/** «أسئلة أخرى»: the same test with other questions; `null` for one that has no others to ask. */
internal fun HifzTestSpec.anew(): HifzTestSpec? {
    val fixed = request.pairs.isNotEmpty() || request.scope?.ayahs?.isNotEmpty() == true
    return if (fixed || again.isNotEmpty() || kind == HifzTestKind.PLACEMENT) null else copy(round = round + 1)
}

internal val HifzSavedTest.spec: HifzTestSpec
    get() = HifzTestSpec(kindOf(marking != null), request, marking, examiner, name = name, recorded = !dry)

/** The kinds a record can hold are those the first version knew: a test of the reader's own is one of practice. */
internal fun kindOf(exam: Boolean): HifzTestKind = if (exam) HifzTestKind.EXAM else HifzTestKind.PRACTICE

internal val quickTest = HifzTestSpec(HifzTestKind.QUICK, quickRequest())

internal fun juzTestOf(juz: Int) = HifzTestSpec(HifzTestKind.JUZ, juzRequest(juz))

/** All the questions it may need: after five of them the answers can already be enough ([placement]). */
internal fun placementOf(juz: Int): HifzTestSpec =
    HifzTestSpec(
        HifzTestKind.PLACEMENT,
        juzRequest(juz).copy(
            kinds = listOf(HifzQuestionKind.CONTINUE),
            count = 2 * PLACEMENT_ROUND,
            leaning = false,
        ),
    )

/** About [pairs] of similar ayahs ([pairId]) and nothing else. */
internal fun pairsTest(pairs: List<String>): HifzTestSpec =
    HifzTestSpec(HifzTestKind.PRACTICE, similarRequest(pairs.size).copy(pairs = pairs))

/** About the similar passages of all that is memorized. */
internal fun similarTest(): HifzTestSpec = HifzTestSpec(HifzTestKind.PRACTICE, similarRequest(SIMILAR_COUNT))

private fun similarRequest(count: Int) = HifzRequest(1, Mushaf.PAGE_COUNT, listOf(HifzQuestionKind.SIMILAR), count)

/** The juz that is exactly [pages], when one is. */
internal fun juzOf(pages: IntRange): Int? = (1..MushafUnits.JUZS).firstOrNull { MushafUnits.pagesOfJuz(it) == pages }

/** The juz a test is about, when it is about one. The pages of a scope only say between which it lies. */
internal val HifzTestSpec.juz: Int?
    get() = if (request.scope == null) juzOf(request.firstPage..request.lastPage) else null

/**
 * What a finished test changes. A placement says where the juz stands first, then what was missed in it. [kept] are the
 * comparisons the reader saved ([pairId]).
 */
internal fun HifzTestRun.commands(
    spec: HifzTestSpec,
    record: HifzRecord,
    at: Long,
    today: Int,
    kept: Set<String> = emptySet(),
): List<HifzCommand> {
    if (!spec.recorded) return emptyList()
    val test = hifzTest(spec.kind, spec.request, answers, at, today, spec.marking, spec.name)
    val strength = placed().takeIf { spec.kind == HifzTestKind.PLACEMENT }
    val pages = spec.request.firstPage..spec.request.lastPage
    val units = record.units.filter { it.mushaf.page in pages }.map { it.id }
    val pairs = answeredPairs(answers, kept).takeIf { it.isNotEmpty() }
    return listOfNotNull(
        strength?.let { HifzCommand.Place(units, it) },
        HifzCommand.Test(test),
        pairs?.let { HifzCommand.Pairs(at, it) },
    )
}

internal const val SIMILAR_COUNT = 5
