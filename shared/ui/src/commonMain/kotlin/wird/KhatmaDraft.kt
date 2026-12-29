package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.wird.WirdKhatma
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.nextRamadan
import kotlinx.serialization.Serializable

/** The plan of a khatma. */
@Serializable
internal data class KhatmaDraft(
    /** By a day, or by so much a day. */
    val dated: Boolean,
    val end: Int,
    /** As it was chosen; [asked] is what the part of the mushaf has of it. */
    val portion: KhatmaPortion,
    val weekdays: Set<Int>,
    /** «رمضان» was chosen: whether it is waited for depends on the khatma this comes to ([waits]). */
    val ramadan: Boolean = false,
    /** The page the reader says they are at; `null` until they say one, and it is then the one the app knows. */
    val at: Int? = null,
    /** The page the preview was told to begin on: of a new khatma alone, as one under way keeps its own ([said]). */
    val start: Int? = null,
    val scope: KhatmaScope = KhatmaScope.WHOLE,
    /** The first and the last juz or surah of [scope]. */
    val from: Int = 1,
    val to: Int = 1,
    /** The pages they come to. */
    val first: Int = 1,
    val last: Int = Mushaf.PAGE_COUNT,
) {
    val plan: WirdKhatmaPlan
        get() = asked.run { WirdKhatmaPlan(end.takeIf { dated }, pages, weekdays, quarters.takeUnless { dated }) }
}

/** The page the draft stands at: the one the reader said, that of the khatma these pages belong to, or their first. */
internal fun KhatmaDraft.page(khatma: WirdKhatma?): Int = said(khatma) ?: under(khatma)?.next ?: first

/** The page the reader said, if any. The one of the preview gives way to a khatma another device began since. */
internal fun KhatmaDraft.said(khatma: WirdKhatma?): Int? = at ?: start.takeIf { under(khatma) == null }

/** [khatma] when it is under way and these pages are its own. */
private fun KhatmaDraft.under(khatma: WirdKhatma?): WirdKhatma? =
    khatma?.takeIf { it.finished == null && it.first == first && it.last == last }

/** Begins with Ramadan. A khatma under way goes on until the end of it instead; another part of the mushaf is a new one. */
internal fun KhatmaDraft.waits(now: WirdShown): Boolean {
    val khatma = under(now.record.khatma)
    return dated && ramadan && nextRamadan(now.today).first > now.today && (khatma == null || khatma.from > now.today)
}

internal fun KhatmaDraft.begins(now: WirdShown): Int = if (waits(now)) nextRamadan(now.today).first else now.today
