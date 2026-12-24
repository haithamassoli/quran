package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.hifz.state

/** Something the reader says they know. [from] and [to] stay `null` for a whole unit. */
internal data class Pick(
    val strength: HifzStrength,
    val from: Int? = null,
    val to: Int? = null,
)

/** What the reader has selected of the mushaf, by [com.haithamassoli.aywabayan.core.hifz.MushafUnit.id]. */
internal data class KnownPicks(
    val units: Map<Int, Pick> = emptyMap(),
) {
    fun holds(ids: Collection<Int>): Boolean = ids.isNotEmpty() && ids.all { it in units }

    /** Selects [ids], or takes them away when all of them are selected. What was picked before keeps its strength. */
    fun toggled(ids: Collection<Int>): KnownPicks =
        if (holds(ids)) {
            KnownPicks(units - ids.toSet())
        } else {
            KnownPicks(units + ids.filter { it !in units }.associateWith { Pick(HifzStrength.UNTESTED) })
        }

    fun graded(
        ids: Collection<Int>,
        strength: HifzStrength,
    ): KnownPicks = KnownPicks(units + ids.mapNotNull { id -> units[id]?.let { id to it.copy(strength = strength) } })

    /** The one strength of all of [ids], or `null` when they differ. */
    fun strengthOf(ids: Collection<Int>): HifzStrength? =
        ids.mapNotNull { units[it]?.strength }.distinct().singleOrNull()

    fun known(): List<HifzKnown> = units.map { (id, pick) -> HifzKnown(id, pick.strength, pick.from, pick.to) }

    /** What to change of [record], so that what was not touched keeps its results and its part of the page. */
    fun changes(record: HifzRecord): List<HifzCommand> {
        val before = of(record).units
        val gone = before.keys.filter { it !in units }
        val said = units.filter { (id, pick) -> before[id] != pick }
        return listOfNotNull(
            HifzCommand.Forget(gone).takeIf { gone.isNotEmpty() },
            HifzCommand.Know(KnownPicks(said).known()).takeIf { said.isNotEmpty() },
        )
    }

    /** As one string: the way through the questions keeps it in the back stack, which outlives the process. */
    fun encoded(): String =
        units.entries.joinToString(",") { (id, pick) ->
            listOfNotNull(id, pick.strength.ordinal, pick.from, pick.to).joinToString(":")
        }

    companion object {
        fun of(record: HifzRecord): KnownPicks =
            KnownPicks(
                record.units.associate { unit ->
                    val whole = unit.from == unit.mushaf.firstAyah && unit.to == unit.mushaf.lastAyah
                    val state = unit.state
                    val strength =
                        if (unit.results.isEmpty()) state.claim ?: HifzStrength.UNTESTED else state.strength
                    unit.id to
                        Pick(strength, unit.from.takeUnless { whole }, unit.to.takeUnless { whole })
                },
            )

        val everything: KnownPicks
            get() = KnownPicks(MushafUnits.all.associate { it.id to Pick(HifzStrength.UNTESTED) })

        fun decoded(text: String): KnownPicks =
            KnownPicks(
                text.split(',').filter { it.isNotEmpty() }.associate { entry ->
                    val fields = entry.split(':').map { it.toInt() }
                    fields[0] to
                        Pick(HifzStrength.entries[fields[1]], fields.getOrNull(2), fields.getOrNull(LAST_FIELD))
                },
            )

        private const val LAST_FIELD = 3
    }
}
