package com.haithamassoli.aywabayan.core.progress

import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.hifz.state
import com.haithamassoli.aywabayan.core.wird.MUSHAF_PAGES
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MilestoneKind {
    /** A khatma of the whole mushaf; [Milestone.number] says which of them. */
    @SerialName("khatma")
    KHATMA,

    /** A juz memorized to its end; [Milestone.number] is the juz. */
    @SerialName("juz")
    JUZ,

    /** The whole Quran memorized. */
    @SerialName("quran")
    QURAN,
}

/** One of «محطات»: something the reader finished, and the [day] they did. */
@Serializable
data class Milestone(
    val kind: MilestoneKind,
    val day: Int,
    val number: Int = 0,
)

/**
 * What the reader finished, the latest first. Only what happened: nothing lists what is still to come, as nobody reads
 * the Quran to fill a cabinet.
 */
fun milestones(
    wird: WirdRecord,
    hifz: HifzRecord,
): List<Milestone> =
    (khatmas(wird) + memorized(hifz))
        // Of one day the whole Quran comes before the juz it ended with.
        .sortedWith(
            compareByDescending<Milestone> { it.day }.thenByDescending { it.kind }.thenByDescending { it.number },
        )

/** Those of the whole mushaf, as only they are called a khatma ([com.haithamassoli.aywabayan.core.wird.khatmasDone]). */
private fun khatmas(record: WirdRecord): List<Milestone> {
    val last = record.khatma?.takeIf { it.pages == MUSHAF_PAGES }?.finished
    val days = record.khatmas.filter { it.pages == MUSHAF_PAGES }.map { it.day } + listOfNotNull(last)
    return days.mapIndexed { index, day -> Milestone(MilestoneKind.KHATMA, day, index + 1) }
}

/**
 * The juz known whole, on the day the last of it was memorized. One the reader knew before the app has no such day and
 * is not among them.
 */
private fun memorized(record: HifzRecord): List<Milestone> {
    val known =
        record.units
            .filter { it.from == it.mushaf.firstAyah && it.to == it.mushaf.lastAyah }
            .associateBy { it.id }
    val whole =
        (1..MushafUnits.JUZS).mapNotNull { juz ->
            val units = MushafUnits.ofJuz(juz).map { known[it.id] ?: return@mapNotNull null }
            juz to units.mapNotNull { it.state.since }.maxOrNull()
        }
    val juzs = whole.mapNotNull { (juz, day) -> day?.let { Milestone(MilestoneKind.JUZ, it, juz) } }
    val quran = juzs.maxOfOrNull { it.day }?.takeIf { whole.size == MushafUnits.JUZS }
    return juzs + listOfNotNull(quran?.let { Milestone(MilestoneKind.QURAN, it) })
}
