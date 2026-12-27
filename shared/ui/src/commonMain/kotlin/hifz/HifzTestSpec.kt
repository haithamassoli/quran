package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzMarking
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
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
import com.haithamassoli.aywabayan.core.hifz.surahRequest
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.serialization.Serializable

/** Who listens to an exam and stops the reader. */
@Serializable
internal enum class HifzExaminer { APP, PERSON }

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
    /** How often they were asked again: missed once more they would be the same screen, already at its result. */
    val round: Int = 0,
)

/** The questions missed in this test, to go over at once; `null` when none was. */
internal fun HifzTestSpec.retry(run: HifzTestRun): HifzTestSpec? {
    val missed = run.answers.filter { it.missed }.map { it.question }
    if (missed.isEmpty() || kind == HifzTestKind.PLACEMENT) return null
    return copy(marking = null, examiner = null, again = missed, round = round + 1)
}

internal val quickTest = HifzTestSpec(HifzTestKind.QUICK, quickRequest())

internal fun juzTestOf(juz: Int) = HifzTestSpec(HifzTestKind.JUZ, juzRequest(juz))

/** Of the kind of a juz: the apps from before there were such could not read a record with another. */
internal fun surahTestOf(surah: Int) = HifzTestSpec(HifzTestKind.JUZ, surahRequest(surah))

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

/** The juz a test is about, when it is about one. */
internal val HifzTestSpec.juz: Int?
    get() = if (request.surah == null) juzOf(request.firstPage..request.lastPage) else null

/** A test under way: its questions stay the same when the app is closed and opened again in the middle. */
@Serializable
internal data class HifzTestRun(
    val questions: List<HifzQuestion>,
    val answers: List<HifzAnswer> = emptyList(),
) {
    val question: HifzQuestion? get() = questions.getOrNull(answers.size)

    /** How firm the juz of a placement is, once its answers say so; a few pages of it may have too few questions. */
    fun placed(): HifzStrength? {
        val right = answers.count { it.grade >= HifzStrength.FAIR }
        return placement(right, answers.size)
    }

    fun finished(kind: HifzTestKind): Boolean =
        answers.isNotEmpty() && (question == null || (kind == HifzTestKind.PLACEMENT && placed() != null))
}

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
    val test = hifzTest(spec.kind, spec.request, answers, at, today, spec.marking)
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
