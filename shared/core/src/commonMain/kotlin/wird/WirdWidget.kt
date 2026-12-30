package com.haithamassoli.aywabayan.core.wird

/**
 * Takes in what the widget counted on the device's day of [command] as read on [day], which is a later one on a trip
 * back over midnight. What is known of the counts stays with the day they are of, or they would be new to the other.
 */
internal fun WirdRecord.tapped(
    command: WirdCommand.Widget,
    day: Int,
): WirdRecord {
    val before = readOn(command.day).taps
    val taps = command.taps
    val known = before.with(taps)
    // Nothing new, nor in counts that are behind, as after a backup was restored.
    if (known == before) return this

    fun more(of: (WirdTaps) -> Int) = (of(taps) - of(before)).coerceAtLeast(0)
    val surahs = taps.surahs.filter { (surah, count) -> count > (before.surahs[surah] ?: 0) }
    val more =
        WirdCommand.Add(
            day,
            more { it.pages } - more { it.pagesBack },
            more { it.minutes } - more { it.minutesBack },
            more { it.tafsir } - more { it.tafsirBack },
            surahs.map { (surah, count) -> if (count % 2 == 0) -surah else surah },
        )
    // Also when a tap and the one that took it back leave nothing to add: it begins the day in any case.
    return add(more).knowing(command.day, known)
}

/** The record with the [taps] of [day] known, and nothing else of that day changed. */
private fun WirdRecord.knowing(
    day: Int,
    taps: WirdTaps,
): WirdRecord {
    val at = days.binarySearchBy(day) { it.day }
    // A day begun for its counts alone has none of the pages of the one before it, and was asked for nothing.
    if (at < 0) {
        val begun = days.toMutableList().apply { add(-at - 1, WirdDay(day, taps = taps)) }
        return copy(days = begun, now = if (isLatest(day)) nowOn(day) else now)
    }
    return copy(days = days.toMutableList().apply { this[at] = this[at].copy(taps = taps) })
}

/**
 * The record of a backup with the counts of [device], whose record it takes the place of, and none of the widget of the
 * device it is from. The widget tells its counts from the first press on, and would add them to what the backup says.
 */
fun WirdRecord.knowingTapsOf(device: WirdRecord): WirdRecord {
    val read = days.map { it.copy(taps = WirdTaps()) }.filter { it != WirdDay(it.day) }
    return device.days.filter { it.taps != WirdTaps() }.fold(copy(days = read)) { all, day ->
        all.knowing(day.day, day.taps)
    }
}

/** The larger of each count: one that is behind, as after a backup was restored, is no tap taken back. */
private fun WirdTaps.with(other: WirdTaps) =
    WirdTaps(
        maxOf(pages, other.pages),
        maxOf(minutes, other.minutes),
        maxOf(tafsir, other.tafsir),
        maxOf(pagesBack, other.pagesBack),
        maxOf(minutesBack, other.minutesBack),
        maxOf(tafsirBack, other.tafsirBack),
        (surahs.keys + other.surahs.keys).associateWith { maxOf(surahs[it] ?: 0, other.surahs[it] ?: 0) },
    )
