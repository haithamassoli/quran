package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzExaminer
import com.haithamassoli.aywabayan.core.hifz.HifzMarking
import com.haithamassoli.aywabayan.core.hifz.HifzPages
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.HifzSavedTest
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.scopeRequest
import kotlinx.serialization.Serializable

/** What ends a test: its number of questions, its time, or the reader. */
internal enum class TestLength { QUESTIONS, TIME, ENDLESS }

/** Which questions a test asks: one kind, those that suit any part of the Quran, or what the reader picks. */
internal enum class TestMix { CONTINUE, MIXED, OWN }

/** The test being put together, or changed. Kept as text through a rotation and the end of the process. */
@Serializable
internal data class TestDraft(
    val exam: Boolean = false,
    val scope: HifzScope = HifzScope(),
    val length: TestLength = TestLength.QUESTIONS,
    val count: Int = Counts[1],
    val minutes: Int = Times[1],
    val lines: Int = LineChoices.first(),
    val mix: TestMix = TestMix.CONTINUE,
    val own: List<HifzQuestionKind> = emptyList(),
    val marking: HifzMarking = HifzMarking(),
    val examiner: HifzExaminer = HifzExaminer.APP,
    /** «تجربة لا تُسجَّل». */
    val dry: Boolean = false,
) {
    val kinds: List<HifzQuestionKind>
        get() =
            when {
                exam || mix == TestMix.CONTINUE -> listOf(HifzQuestionKind.CONTINUE)
                mix == TestMix.MIXED -> MixedKinds
                else -> own
            }

    val request: HifzRequest
        get() =
            scopeRequest(scope, kinds, count, lines).copy(
                leaning = !exam,
                minutes = if (length == TestLength.TIME) minutes else 0,
                endless = length == TestLength.ENDLESS,
            )

    val spec: HifzTestSpec
        get() =
            HifzTestSpec(
                kindOf(exam),
                request,
                marking.takeIf { exam },
                examiner.takeIf { exam },
                recorded = !dry,
            )

    fun saved(
        id: Long,
        name: String,
        at: Long,
    ) = HifzSavedTest(id, name, request, marking.takeIf { exam }, examiner.takeIf { exam }, at, dry)

    /** Whoever opened the ajza' and took none did not ask for everything. */
    fun ready(tab: ScopeTab): Boolean = kinds.isNotEmpty() && (tab == ScopeTab.ALL || !scope.isEverything)

    /** With pages written and not added yet: to the reader they are chosen. */
    fun with(pages: HifzPages?): TestDraft = if (pages == null) this else copy(scope = scope.with(pages))

    companion object {
        /** An exam begins with what the reader prepares for, when they said so. */
        fun new(
            exam: Boolean,
            record: HifzRecord,
        ): TestDraft {
            if (!exam) return TestDraft()
            val goal = record.plan.goal?.let { HifzScope(pages = listOf(HifzPages(it.firstPage, it.lastPage))) }
            return TestDraft(exam = true, scope = goal ?: HifzScope(), lines = LineChoices.last())
        }

        fun of(test: HifzSavedTest): TestDraft {
            val request = test.request
            val length =
                when {
                    request.endless -> TestLength.ENDLESS
                    request.minutes > 0 -> TestLength.TIME
                    else -> TestLength.QUESTIONS
                }
            val mix =
                when (request.kinds.toSet()) {
                    setOf(HifzQuestionKind.CONTINUE) -> TestMix.CONTINUE
                    MixedKinds.toSet() -> TestMix.MIXED
                    else -> TestMix.OWN
                }
            return TestDraft(
                exam = test.marking != null,
                scope = request.scope ?: HifzScope(),
                length = length,
                count = request.count,
                minutes = request.minutes.takeIf { it > 0 } ?: Times[1],
                lines = request.lines,
                mix = mix,
                own = request.kinds.takeIf { mix == TestMix.OWN }.orEmpty(),
                marking = test.marking ?: HifzMarking(),
                examiner = test.examiner ?: HifzExaminer.APP,
                dry = test.dry,
            )
        }
    }
}

internal val Counts = listOf(3, 5, 10, 20)
internal val Times = listOf(5, 10, 15, 30)

/** «قصير», «متوسط» and «صفحة». */
internal val LineChoices = listOf(3, 7, 15)

/** Without those that only suit whoever knows a page by its number or many surahs in a row. */
private val MixedKinds =
    listOf(
        HifzQuestionKind.CONTINUE,
        HifzQuestionKind.COMPLETE,
        HifzQuestionKind.PREVIOUS,
        HifzQuestionKind.JOIN,
        HifzQuestionKind.ORDER,
        HifzQuestionKind.SIMILAR,
    )
