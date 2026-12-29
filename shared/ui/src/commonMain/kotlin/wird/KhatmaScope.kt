package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.wird.surahPages
import kotlinx.serialization.Serializable

/** The surah the last juz begins with. */
private const val AN_NABA = 78

/** What a khatma goes through. */
@Serializable
internal enum class KhatmaScope { WHOLE, JUZ, SURAH }

/** [scope] from its juz or surah [from] to [to]. The reader's place was in other pages, so it is asked for again. */
internal fun KhatmaDraft.over(
    scope: KhatmaScope,
    from: Int = 1,
    to: Int = from,
): KhatmaDraft {
    val pages = scope.pages(from, to)
    return copy(scope = scope, from = from, to = to, first = pages.first, last = pages.last, at = null, start = null)
}

/** What [scope] starts with when it is chosen: the last juz, by its number or by its surahs, as most readers begin there. */
internal fun KhatmaDraft.startOf(scope: KhatmaScope): KhatmaDraft =
    over(scope, if (scope == KhatmaScope.SURAH) AN_NABA else scope.count, scope.count)

/**
 * The scope of [pages], as the record keeps no other. Several short surahs share a page, and these are then the first
 * that begins on it and the last that ends on it, so that none that is read goes unnamed. The web names them the same.
 */
internal fun KhatmaDraft.over(pages: IntRange): KhatmaDraft {
    fun first(scope: KhatmaScope) = (1..scope.count).firstOrNull { scope.pages(it, it).first == pages.first }

    fun last(scope: KhatmaScope) = (1..scope.count).lastOrNull { scope.pages(it, it).last == pages.last }
    return if (pages == KhatmaScope.WHOLE.pages(1, 1)) {
        this
    } else {
        val scope =
            if (first(KhatmaScope.JUZ) != null &&
                last(KhatmaScope.JUZ) != null
            ) {
                KhatmaScope.JUZ
            } else {
                KhatmaScope.SURAH
            }
        val from = first(scope) ?: 1
        val to = last(scope) ?: scope.count
        copy(scope = scope, from = from, to = maxOf(from, to), first = pages.first, last = pages.last)
    }
}

/** How many there are to choose from. */
internal val KhatmaScope.count: Int
    get() =
        when (this) {
            KhatmaScope.WHOLE -> 1
            KhatmaScope.JUZ -> MushafUnits.JUZS
            KhatmaScope.SURAH -> TOTAL_SURAHS
        }

private fun KhatmaScope.pages(
    from: Int,
    to: Int,
): IntRange =
    when (this) {
        KhatmaScope.WHOLE -> 1..Mushaf.PAGE_COUNT
        KhatmaScope.JUZ -> MushafUnits.pagesOfJuz(from).first..MushafUnits.pagesOfJuz(to).last
        KhatmaScope.SURAH -> surahPages(from).first..surahPages(to).last
    }
