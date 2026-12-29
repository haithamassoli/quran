package com.haithamassoli.aywabayan.core.hifz

/** A few questions about a juz say nothing against what the app has heard of a unit: only the unheard ones are placed. */
internal fun HifzRecord.placed(
    command: HifzCommand.Place,
    today: Int,
): HifzRecord {
    val asked = command.units.toSet()
    val state = claimed(command.grade).copy(strength = command.grade, last = today)
    return copy(
        units =
            units.map { unit ->
                val unheard = unit.base.strength == HifzStrength.UNTESTED && unit.results.all { it.probe }
                if (unit.id in asked && unheard) unit.copy(base = state) else unit
            },
    )
}

private fun claimed(strength: HifzStrength) =
    HifzState(
        weak =
            when (strength) {
                HifzStrength.LOST -> 1
                HifzStrength.WEAK -> CLAIMED_WEAK_GAP
                else -> 0
            },
        claim = strength.takeIf { it != HifzStrength.UNTESTED },
    )

internal fun HifzRecord.knowing(known: List<HifzKnown>): HifzRecord {
    val next = units.associateByTo(mutableMapOf()) { it.id }
    for (part in known) {
        val unit = MushafUnits.of(part.unit) ?: continue
        val from = (part.from ?: unit.firstAyah).coerceIn(unit.ayahs)
        val to = (part.to ?: unit.lastAyah).coerceIn(from, unit.lastAyah)
        val before = next[unit.id]
        next[unit.id] =
            if (before == null) {
                HifzUnit(unit.id, from, to, claimed(part.strength))
            } else {
                // What it knew before the app is no lesson of the day the rest of it was memorized on.
                before.said(part.strength).copy(
                    from = minOf(before.from, from),
                    to = maxOf(before.to, to),
                    learned = before.lessons,
                )
            }
    }
    return copy(units = next.values.sortedBy { it.id })
}

/**
 * The unit when the reader says it stands at [strength]. They know better than its last recitation, which takes that
 * grade; the ones before it stay, and so does what is still to come of its early reviews. «لا أدري» says nothing
 * against what was heard.
 */
private fun HifzUnit.said(strength: HifzStrength): HifzUnit {
    val last = results.lastOrNull { !it.probe }
    val heard = last != null || base.strength != HifzStrength.UNTESTED
    return when {
        heard && (strength == state.strength || strength == HifzStrength.UNTESTED) -> {
            this
        }

        last != null -> {
            val right = strength == HifzStrength.STRONG
            val said =
                last.copy(
                    grade = strength,
                    faults = if (right) 0 else last.faults,
                    ayahs = if (right) emptyList() else last.ayahs,
                )
            // Questions asked since then are answered by it as well.
            copy(results = results.filter { it.at < last.at } + said)
        }

        else -> {
            copy(base = claimed(strength), results = emptyList())
        }
    }
}

private const val CLAIMED_WEAK_GAP = 3
