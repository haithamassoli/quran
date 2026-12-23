package com.haithamassoli.aywabayan.core.practice

/** How well the reader knew a page the last time they recited it from memory («خريطة الحفظ»). */
enum class PageStanding(
    val id: String,
) {
    CLEAN("clean"),
    FEW("few"),
    MANY("many"),
    ;

    companion object {
        /**
         * [mistakes] are those of memory only, not the notes on pronunciation. A word looked at is as good as
         * forgotten, so [hints] weigh the same. A rate rather than a number: a long page is not judged harder.
         */
        fun of(
            words: Int,
            mistakes: Int,
            hints: Int,
        ): PageStanding {
            val missed = mistakes + hints
            return when {
                missed == 0 -> CLEAN
                missed <= FEW_MISSED && missed * PERCENT <= words * FEW_PERCENT -> FEW
                else -> MANY
            }
        }
    }
}

/**
 * Whether a recitation covered a page well enough to judge the whole of it. [reached] tells for each word of the page,
 * in reading order, whether it was heard or noted as missed. Both ends count, so that a reader who stops a few lines
 * early does not get a colour for the page; between them the tracker may miss some words.
 */
fun coversPage(reached: List<Boolean>): Boolean =
    reached.isNotEmpty() &&
        reached.take(EDGE_WORDS).any { it } &&
        reached.takeLast(EDGE_WORDS).any { it } &&
        reached.count { it } * PERCENT >= reached.size * COVERED_PERCENT

private const val PERCENT = 100
private const val FEW_MISSED = 2
private const val FEW_PERCENT = 5
private const val COVERED_PERCENT = 80
private const val EDGE_WORDS = 5
