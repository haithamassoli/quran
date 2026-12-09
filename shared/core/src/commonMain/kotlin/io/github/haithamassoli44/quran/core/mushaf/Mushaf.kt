package io.github.haithamassoli44.quran.core.mushaf

/** Geometry constants of the Madani mushaf (1441 AH edition) whose line images the app ships. */
object Mushaf {
    /** Number of pages, `1..PAGE_COUNT`. */
    const val PAGE_COUNT: Int = 604

    /** Every page has this many line slots, `1..LINES_PER_PAGE`, some of which may be empty. */
    const val LINES_PER_PAGE: Int = 15

    /** Whether [page] is a valid page number. */
    fun isValidPage(page: Int): Boolean = page in 1..PAGE_COUNT

    /** Odd pages are right-hand pages in a bound mushaf. */
    fun isRightPage(page: Int): Boolean = page % 2 == 1
}
