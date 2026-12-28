package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.serialization.Serializable

/** What a test asks about, and how much. */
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
    /** Ask about these parts instead of the pages, and only about what of them is memorized. */
    val scope: HifzScope? = null,
    /** It goes on for so long instead of for [count] questions; 0 without a clock. */
    val minutes: Int = 0,
    /** It goes on until the reader ends it. */
    val endless: Boolean = false,
) {
    /** How many questions it has is not known before its end: [hifzDeck] gives some, and more after them. */
    val open: Boolean get() = endless || minutes > 0
}

/** A request about [scope]. The pages are those it lies between, for what only knows of pages. */
fun scopeRequest(
    scope: HifzScope,
    kinds: List<HifzQuestionKind>,
    count: Int,
    lines: Int = 3,
): HifzRequest {
    val pages = scope.resolved().map { it.page }
    return HifzRequest(pages.first(), pages.last(), kinds, count, lines, scope = scope)
}

/** «اختبار سريع»: three questions out of all that is memorized, each answered in a few words or lines. */
fun quickRequest(): HifzRequest =
    HifzRequest(1, Mushaf.PAGE_COUNT, listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.COMPLETE), QUICK_QUESTIONS)

fun juzRequest(juz: Int): HifzRequest {
    val pages = MushafUnits.pagesOfJuz(juz)
    val kinds = listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.PREVIOUS, HifzQuestionKind.JOIN)
    return HifzRequest(pages.first, pages.last, kinds, JUZ_QUESTIONS)
}

private const val QUICK_QUESTIONS = 3

/** «سؤال من كل ربع»: a juz has eight. */
private const val JUZ_QUESTIONS = 8
