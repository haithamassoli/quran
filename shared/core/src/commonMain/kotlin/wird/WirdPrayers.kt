package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.util.ceilDiv
import kotlinx.serialization.Serializable

// The day of «وردي» laid out over the five prayers. A way to look at the same portions and no more: the day still has
// one of each, counted together, and nothing is late because a prayer has passed.

/** What of one wird is suggested after a prayer. */
@Serializable
data class WirdPart(
    val kind: WirdKind,
    /** Pages or minutes, as [pages] says. */
    val amount: Int,
    val pages: Boolean,
    /** Whether the day has already come this far, whenever it was read. */
    val done: Boolean,
    /** The pages of a khatma or a surah. */
    val first: Int? = null,
    val last: Int? = null,
    val surah: Int? = null,
)

/** A [prayer], 0 for Fajr to 4 for Isha, and what is suggested after it. */
@Serializable
data class WirdStop(
    val prayer: Int,
    val parts: List<WirdPart>,
)

/**
 * The portions of [today] over the prayers: pages in five parts where there are enough of them, everything else whole
 * after one prayer. Empty when the day asks for nothing.
 *
 * @param surahs the prayer the reader wants to be reminded of a surah after, by its number: it is read there.
 */
fun wirdPrayers(
    record: WirdRecord,
    today: Int,
    surahs: Map<Int, Int> = emptyMap(),
): List<WirdStop> {
    val on = wirdOn(record, today, today)
    val asked = on.stands.filter { it.target > 0 }
    if (on.paused || asked.isEmpty()) return emptyList()
    val stops = List(PRAYERS) { mutableListOf<WirdPart>() }
    for (stand in asked) {
        when {
            stand.surah != null -> {
                val pages = surahPages(stand.surah)
                stops[surahs[stand.surah] ?: usualPrayer(stand.surah)] +=
                    stand.whole(pages.first, pages.last)
            }

            stand.pages && stand.target >= PRAYERS -> {
                val pages = if (stand.kind == WirdKind.KHATMA) record.khatmaPages(stand, today) else emptyList()
                stand.spread(pages).forEachIndexed { prayer, part -> stops[prayer] += part }
            }

            else -> {
                val pages = if (stand.kind == WirdKind.KHATMA) record.khatmaPages(stand, today) else emptyList()
                // The tafsir takes sitting down for, which the evening has more of.
                stops[if (stand.kind == WirdKind.TAFSIR) MAGHRIB else FAJR] +=
                    stand.whole(pages.firstOrNull(), pages.lastOrNull())
            }
        }
    }
    return stops.mapIndexed { prayer, parts -> WirdStop(prayer, parts) }
}

private fun WirdStand.whole(
    first: Int?,
    last: Int?,
) = WirdPart(kind, target, pages, state == WirdState.DONE, first, last, surah)

/** In five parts as even as they get, each done once the day has read up to its end. */
private fun WirdStand.spread(of: List<Int>): List<WirdPart> {
    fun end(prayer: Int) = ceilDiv(target * (prayer + 1), PRAYERS)
    return List(PRAYERS) { prayer ->
        val from = if (prayer == 0) 0 else end(prayer - 1)
        val to = end(prayer)
        WirdPart(kind, to - from, pages = true, done = value >= to, of.getOrNull(from), of.getOrNull(to - 1))
    }
}

/** «الملك» at night and the others by day, as their reminders are (`surahTime`). */
private fun usualPrayer(surah: Int) = if (surah == MULK_SURAH) ISHA else FAJR

private const val FAJR = 0
private const val MAGHRIB = 3
private const val ISHA = 4
