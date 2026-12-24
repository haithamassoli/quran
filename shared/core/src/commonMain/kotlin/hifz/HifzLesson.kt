package com.haithamassoli.aywabayan.core.hifz

/** The next ayahs to memorize: as many as fill [lines], and none while the reader has put it off. */
internal fun HifzRecord.lesson(
    today: Int,
    lines: Int = plan.newLines,
): List<HifzItem> {
    // What is left of a lesson begun can be too little for another; a plan of so few lines is the reader's choice.
    val enough = lines == plan.newLines || lines >= SMALLEST_LESSON
    if (lines <= 0 || !enough || (plan.newFrom ?: today) > today) return emptyList()
    var left = lines
    // A line or two left over, of the lesson or of the page, is not worth a lesson of its own.
    val items = mutableListOf<HifzItem>()
    for (gap in gaps()) {
        val (unit, ayahs) = gap
        val reached = minOf(unit.reaching(ayahs.first, left), ayahs.last)
        val short = reached < ayahs.last && unit.lines(reached + 1, ayahs.last) < SMALLEST_LESSON
        val to = if (short) ayahs.last else reached
        val taken = unit.lines(ayahs.first, to)
        items += HifzItem(unit.id, ayahs.first, to, HifzPart.NEW, HifzReason.LESSON, taken)
        left -= taken
        if (left < SMALLEST_LESSON) break
    }
    return items
}

/** The stretches not memorized yet, in the order the reader memorizes them. */
private fun HifzRecord.gaps(): Sequence<Pair<MushafUnit, IntRange>> {
    val known = units.associateBy { it.id }
    val goal = plan.goal
    val order =
        if (plan.order == HifzOrder.BACKWARD) {
            MushafUnits.all
                .groupBy { it.surah }
                .values
                .reversed()
                .flatten()
        } else {
            val (before, after) = MushafUnits.all.partition { it.page < plan.start }
            after + before
        }
    val (first, rest) = order.partition { goal != null && it.page in goal.firstPage..goal.lastPage }
    return (first + rest).asSequence().mapNotNull { unit ->
        val part = known[unit.id]
        when {
            part == null -> unit to unit.ayahs
            part.from > unit.firstAyah -> Pair(unit, unit.firstAyah until part.from)
            part.to < unit.lastAyah -> Pair(unit, part.to + 1..unit.lastAyah)
            else -> null
        }
    }
}

private const val SMALLEST_LESSON = 3
