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
import com.haithamassoli.aywabayan.core.hifz.hifzTest
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.hifz.placement
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.serialization.Serializable

/** A test to take, kept in the back stack. [marking] makes it an exam, which counts prompts instead of a grade. */
@Serializable
internal data class HifzTestSpec(
    val kind: HifzTestKind,
    val request: HifzRequest,
    val marking: HifzMarking? = null,
)

internal val quickTest =
    HifzTestSpec(
        HifzTestKind.QUICK,
        HifzRequest(1, Mushaf.PAGE_COUNT, listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.COMPLETE), QUICK_COUNT),
    )

internal fun juzTestOf(juz: Int): HifzTestSpec =
    HifzTestSpec(
        HifzTestKind.JUZ,
        juzRequest(
            juz,
            listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.PREVIOUS, HifzQuestionKind.JOIN),
            QUARTERS,
        ),
    )

/** All the questions it may need: after five of them the answers can already be enough ([placement]). */
internal fun placementOf(juz: Int): HifzTestSpec =
    HifzTestSpec(
        HifzTestKind.PLACEMENT,
        juzRequest(juz, listOf(HifzQuestionKind.CONTINUE), 2 * PLACEMENT_ROUND).copy(leaning = false),
    )

private fun juzRequest(
    juz: Int,
    kinds: List<HifzQuestionKind>,
    count: Int,
): HifzRequest = MushafUnits.pagesOfJuz(juz).let { HifzRequest(it.first, it.last, kinds, count) }

/** The juz a test is about, when it is about one. */
internal val HifzTestSpec.juz: Int?
    get() = (1..MushafUnits.JUZS).firstOrNull { MushafUnits.pagesOfJuz(it) == request.firstPage..request.lastPage }

/** A test under way: its questions stay the same when the app is closed and opened again in the middle. */
@Serializable
internal data class HifzTestRun(
    val questions: List<HifzQuestion>,
    val answers: List<HifzAnswer> = emptyList(),
) {
    val question: HifzQuestion? get() = questions.getOrNull(answers.size)

    /** How firm the juz of a placement is, once its answers say so; also when it ran out of questions to ask. */
    fun placed(): HifzStrength? {
        val right = answers.count { it.grade >= HifzStrength.FAIR }
        val settled = placement(right, answers.size)
        return when {
            settled != null || question != null || answers.isEmpty() -> settled

            // A few pages of a juz give fewer than five questions.
            right == answers.size -> HifzStrength.STRONG

            right * 2 >= answers.size -> HifzStrength.FAIR

            else -> HifzStrength.WEAK
        }
    }

    fun finished(kind: HifzTestKind): Boolean =
        answers.isNotEmpty() && if (kind == HifzTestKind.PLACEMENT) placed() != null else question == null
}

/** What a finished test changes. A placement also says where the juz stands, after its questions have been counted. */
internal fun HifzTestRun.commands(
    spec: HifzTestSpec,
    record: HifzRecord,
    at: Long,
    today: Int,
): List<HifzCommand> {
    val test = hifzTest(spec.kind, spec.request, answers, at, today, spec.marking)
    val strength = placed().takeIf { spec.kind == HifzTestKind.PLACEMENT }
    val pages = spec.request.firstPage..spec.request.lastPage
    val units = record.units.filter { it.mushaf.page in pages }.map { it.id }
    return listOfNotNull(HifzCommand.Test(test), strength?.let { HifzCommand.Place(units, it) })
}

private const val QUICK_COUNT = 3

/** «سؤال من كل ربع»: a juz has eight. */
private const val QUARTERS = 8
