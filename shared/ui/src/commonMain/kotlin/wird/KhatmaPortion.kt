package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.wird.Quarters
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.hifz.JuzForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_ahzab
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_quarters
import com.haithamassoli.aywabayan.ui.resources.wird_scope_juz
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt

/** What the days of a khatma are counted in, the smallest first. */
@Serializable
internal enum class KhatmaUnit(
    /** How many quarters of a hizb one is; `null` for a page, which is no number of them. */
    val quarters: Int?,
    val label: StringResource,
    val forms: CountForms,
) {
    PAGES(null, Res.string.wird_pages, PageForms),
    QUARTERS(1, Res.string.wird_quarters, QuarterForms),
    AHZAB(Quarters.IN_HIZB, Res.string.wird_ahzab, HizbForms),
    AJZA(Quarters.IN_JUZ, Res.string.wird_scope_juz, JuzForms),
}

/** So many of [unit] a day. */
@Serializable
internal data class KhatmaPortion(
    val unit: KhatmaUnit,
    val count: Int,
) {
    val quarters: Int? get() = unit.quarters?.times(count)

    /** Of quarters about as many, as they are not all as long. */
    val pages: Int get() = quarters?.let(Quarters::pages) ?: count
}

/** The portion of a plan, which keeps pages or quarters alone: in the largest unit it is a whole number of. */
internal fun khatmaPortion(
    rate: Int,
    quarters: Int?,
): KhatmaPortion {
    val unit = KhatmaUnit.entries.last { it.quarters == null || (quarters != null && quarters % it.quarters == 0) }
    return KhatmaPortion(unit, unit.quarters?.let { (quarters ?: 0) / it } ?: rate)
}

/** The units the part of the mushaf has at least one of: a day of a juz is no portion of «يس». */
internal val KhatmaDraft.units: List<KhatmaUnit> get() = KhatmaUnit.entries.filter { most(it) > 0 }

/** How many of [unit] the part of the mushaf has. */
internal fun KhatmaDraft.most(unit: KhatmaUnit): Int {
    val size = unit.quarters ?: return last - first + 1
    // A quarter ends where the next begins, and the last of the mushaf with it.
    val ends = Quarters.starts.count { it in first + 1..last + 1 } + if (last == Mushaf.PAGE_COUNT) 1 else 0
    return ends / size
}

/**
 * What is asked for a day: the portion that was chosen, as far as the part of the mushaf has as much. The choice itself
 * stays, so that looking at a surah and going back to the whole mushaf does not make it smaller.
 */
internal val KhatmaDraft.asked: KhatmaPortion
    get() {
        val most = most(portion.unit)
        return when {
            portion.count <= most -> portion
            most > 0 -> portion.copy(count = most)
            else -> KhatmaPortion(KhatmaUnit.PAGES, portion.pages.coerceAtMost(most(KhatmaUnit.PAGES)))
        }
    }

/** About as much a day, counted in [unit]: 20 pages are a juz, and a juz is 20 pages. */
internal fun KhatmaDraft.countedIn(unit: KhatmaUnit): KhatmaDraft {
    val now = asked
    val quarters = now.quarters?.toDouble() ?: (now.pages * Quarters.COUNT / Mushaf.PAGE_COUNT.toDouble())
    val count = unit.quarters?.let { (quarters / it).roundToInt() } ?: now.pages
    return copy(portion = KhatmaPortion(unit, count.coerceIn(1, most(unit))))
}
