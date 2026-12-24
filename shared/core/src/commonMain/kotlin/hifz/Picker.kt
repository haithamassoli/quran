package com.haithamassoli.aywabayan.core.hifz

/** Chooses the items of the portion of [today]; what is [taken] already is not chosen again. */
internal class Picker(
    private val record: HifzRecord,
    private val today: Int,
    private val taken: MutableSet<Int>,
) {
    fun night(): List<HifzItem> {
        val goal = record.plan.goal ?: return emptyList()
        val night = today - goal.day + 1
        val tonight = goal.night(night).mapTo(mutableSetOf()) { it.id }
        return record.units
            .filter { it.id in tonight && taken.add(it.id) }
            .map { it.item(HifzPart.NIGHT, HifzReason.NIGHT, night) }
    }

    /** The recent and the weak, each with its share of [budget] and both within [room]. */
    fun repairs(
        budget: Int,
        room: Int,
    ): List<HifzItem> {
        val share = if (record.plan.path == HifzPath.RESTORE) RESTORE_SHARE else WEAK_SHARE
        val most = mapOf(HifzPart.RECENT to (budget * RECENT_SHARE).toInt(), HifzPart.WEAK to (budget * share).toInt())
        // With time for a page or two of them, each has its days.
        val weakFirst = room < 2 * PAGE_LINES && today % 2 == 1
        var left = room
        return most.entries.sortedBy { (it.key == HifzPart.RECENT) == weakFirst }.flatMap { (part, lines) ->
            val allowed = minOf(lines, left)
            val items = if (part == HifzPart.RECENT) recent(allowed) else weak(allowed)
            items.also { left -= it.sumOf { item -> item.lines } }
        }
    }

    private fun recent(lines: Int): List<HifzItem> =
        record.recentDue(today).filter { it.id !in taken }.upTo(lines).map {
            it.item(HifzPart.RECENT, HifzReason.MEMORIZED, today - (it.state.since ?: today))
        }

    private fun weak(lines: Int): List<HifzItem> =
        record.units
            .filter { it.id !in taken && it.state.weak > 0 && it.overdue(it.state.weak) >= 1 }
            // What is nearest to memory comes back soonest, so it is repaired first.
            .sortedWith(compareByDescending<HifzUnit> { it.nearness }.thenByDescending { it.overdue(it.state.weak) })
            .upTo(lines)
            .map {
                val state = it.state
                if (state.faults > 0) {
                    it.item(HifzPart.WEAK, HifzReason.FAULTS, state.faults)
                } else {
                    it.item(HifzPart.WEAK, HifzReason.CLAIMED)
                }
            }

    private val pool by lazy { record.roundUnits(today).filter { it.state.step >= HIFZ_STEPS } }

    /** What tomorrow's night recites is gone over today, before the round. */
    private val tomorrow by lazy {
        val goal = record.plan.goal
        val night = goal?.night(today - goal.day + 2).orEmpty().mapTo(mutableSetOf()) { it.id }
        pool.filter { it.id in night }
    }

    /** The next units of the round from where it stopped, at least a week for all of it however little there is. */
    fun round(lines: Int): List<HifzItem> {
        if (pool.isEmpty() || lines <= 0) return emptyList()
        val at = pool.indexOfFirst { it.id >= record.sweep }.coerceAtLeast(0)
        val week = (pool.sumOf { it.lines } + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK
        return (tomorrow + pool.drop(at) + pool.take(at))
            .distinctBy { it.id }
            .filter { it.id !in taken }
            .upTo(minOf(lines, maxOf(week, PAGE_LINES)))
            .map { it.roundItem() }
    }

    /**
     * The share of today of a round in [days] equal ones, from where it stopped. The lines are shared out over the
     * whole round: filling each day separately leaves a part of a page over every time, and a round of ten days took
     * seventeen.
     */
    fun cycleRound(
        days: Int,
        kept: List<HifzItem>,
    ): List<HifzItem> {
        if (pool.isEmpty()) return emptyList()
        val total = pool.sumOf { it.lines }
        var before = 0
        val shares =
            pool.associate { unit ->
                val middle = before + unit.lines / 2
                before += unit.lines
                unit.id to middle * days / total
            }
        // Worked out again in the middle of the day, it is still the share the day began with.
        val begun = kept.firstOrNull { it.part == HifzPart.ROUND && it.unit in shares }?.unit
        val from = begun ?: (pool.firstOrNull { it.id >= record.sweep } ?: pool.first()).id
        val share = pool.filter { shares[it.id] == shares[from] && (begun != null || it.id >= from) }
        return (tomorrow + share).distinctBy { it.id }.filter { taken.add(it.id) }.map { it.roundItem() }
    }

    private fun HifzUnit.roundItem(): HifzItem {
        val last = state.last ?: return item(HifzPart.ROUND, HifzReason.UNTESTED)
        return item(HifzPart.ROUND, HifzReason.IDLE, today - last)
    }

    /** From the front while they fit in [lines]; the first always does, or a long unit would never come. */
    private fun List<HifzUnit>.upTo(lines: Int): List<HifzUnit> {
        if (lines <= 0) return emptyList()
        var used = 0
        return takeWhile { unit ->
            val fits = used == 0 || used + unit.lines <= lines
            used += unit.lines
            fits
        }.onEach { taken += it.id }
    }

    private fun HifzUnit.overdue(gap: Int): Double =
        state.last?.let { (today - it).toDouble() / gap } ?: Double.MAX_VALUE
}

private val HifzUnit.nearness: Int
    get() = state.run { if (strength == HifzStrength.UNTESTED) claim ?: strength else strength }.ordinal

private fun HifzUnit.item(
    part: HifzPart,
    reason: HifzReason,
    count: Int = 0,
) = HifzItem(id, from, to, part, reason, count)

/** What was memorized lately and is due again, the most overdue first. */
internal fun HifzRecord.recentDue(today: Int): List<HifzUnit> =
    units
        .mapNotNull { unit ->
            val state = unit.state
            val gap = RecentGaps.getOrNull(state.step) ?: return@mapNotNull null
            val waited = today - (state.last ?: return@mapNotNull unit to Double.MAX_VALUE)
            if (waited >= gap) unit to waited.toDouble() / gap else null
        }.sortedByDescending { it.second }
        .map { it.first }

private const val RECENT_SHARE = 0.4
private const val WEAK_SHARE = 0.2
private const val RESTORE_SHARE = 0.6
