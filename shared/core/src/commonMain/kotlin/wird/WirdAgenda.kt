package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.Serializable

// The wirds of a day beside each other, as «وردي» and its widget list them.

/** One wird of a day, and the pages it is read from: `null` where they are not known, or are the reader's to choose. */
@Serializable
data class WirdItem(
    val stand: WirdStand,
    /** The first page still to read of a khatma or a surah, and once it is done the first that was. */
    val first: Int? = null,
    val last: Int? = null,
)

/** A wird the day does not ask for, and the next [day] that does. */
@Serializable
data class WirdLater(
    val kind: WirdKind,
    val day: Int,
    /** The days of the week it is read on, 0 for Sunday. */
    val weekdays: List<Int>,
    val surah: Int? = null,
)

/** All the wirds of a [day], those it asks for and those that wait. */
@Serializable
data class WirdAgenda(
    val day: Int,
    /** What the day asks for, and an open wird: first what is still to read, as that is what the reader looks for. */
    val items: List<WirdItem>,
    val later: List<WirdLater>,
    /** How the day went as a whole. */
    val whole: WirdWhole,
    /** The day the portions come back, when the reader paused them until one. */
    val until: Int? = null,
)

/** All the wirds of one day as one: what its ring in a week, or its mark in a widget, says. */
@Serializable
data class WirdWhole(
    val state: WirdState,
    /** How many wirds are done of those that are [asked] for. An open wird is neither. */
    val done: Int = 0,
    val asked: Int = 0,
    /** How much of them all was read, from 0 to 1, each wird counting the same. */
    val share: Double = 0.0,
)

fun wirdAgenda(
    record: WirdRecord,
    day: Int,
    today: Int,
): WirdAgenda = wirdAgendas(record, day..day, today).single()

/**
 * [wirdAgenda] for each of [days]: what the khatma leaves to the days to come is worked out once for them all. They
 * stand as if every day before them were read as [planned], or as if nothing more were: what a widget says on a day
 * that comes without the app having run.
 */
fun wirdAgendas(
    record: WirdRecord,
    days: IntRange,
    today: Int,
    planned: Boolean = true,
): List<WirdAgenda> {
    val ahead = if (planned && days.last > today) khatmaAhead(record, today, days.last - today + 1) else emptyList()
    val byDay = ahead.associateBy { it.day }
    // The projection runs to the last of the days unless the khatma ends before it.
    val finished = ahead.lastOrNull()?.day?.takeIf { ahead.sumOf { it.pages } >= (record.khatma?.left ?: 0) }
    return days.map { day ->
        val read = finished != null && day > maxOf(today, finished)
        record.agenda(day, today, byDay[day].takeIf { day > today }, read)
    }
}

private fun WirdRecord.agenda(
    day: Int,
    today: Int,
    ahead: WirdAhead?,
    /** Its khatma is read by then. */
    read: Boolean,
): WirdAgenda {
    val on =
        wirdOn(this, day, today).let { on ->
            if (read) on.copy(stands = on.stands.filter { it.kind != WirdKind.KHATMA }) else on
        }
    val items =
        on.stands.filter { it.state != WirdState.REST }.sortedBy { it.state == WirdState.DONE }.map { stand ->
            when {
                stand.surah != null -> surahItem(stand, day)

                stand.kind != WirdKind.KHATMA -> WirdItem(stand)

                // What the days before it leave to read, and not the rate of today.
                ahead != null -> WirdItem(stand.copy(target = ahead.pages), ahead.first, ahead.last)

                else -> khatmaItem(stand, day, today)
            }
        }
    val later = if (on.paused) emptyList() else later(day).filter { !read || it.kind != WirdKind.KHATMA }
    return WirdAgenda(day, items, later, on.whole, on.until)
}

private fun WirdRecord.surahItem(
    stand: WirdStand,
    day: Int,
): WirdItem {
    val pages = surahPages(stand.surah ?: return WirdItem(stand))
    val from = if (stand.pending) surahPage(stand.surah, day) else pages.first
    return WirdItem(stand, from, pages.last)
}

/** Which pages an earlier day read is not kept, so it tells none. */
private fun WirdRecord.khatmaItem(
    stand: WirdStand,
    day: Int,
    today: Int,
): WirdItem {
    val pages = if (day >= today) khatmaPages(stand, day) else emptyList()
    val shown = if (stand.pending) pages.filter { it !in khatma?.read.orEmpty() } else pages
    return WirdItem(stand, shown.firstOrNull(), shown.lastOrNull())
}

/** The pages of the khatma's portion of the latest [day], in order: those it took, then those it still asks for. */
internal fun WirdRecord.khatmaPages(
    stand: WirdStand,
    day: Int,
): List<Int> {
    val khatma = khatma ?: return emptyList()
    val taken = if (days.lastOrNull()?.day == day) now.taken(readOn(day)).sorted() else emptyList()
    return taken + (khatma.first..khatma.last).filter { it !in khatma.read && it !in taken }.take(stand.left)
}

/** The wirds in force that [day] does not ask for, the soonest first. */
private fun WirdRecord.later(day: Int): List<WirdLater> {
    val plans =
        listOf(WirdKind.KHATMA, WirdKind.READING, WirdKind.TAFSIR).mapNotNull { kind ->
            if (kind == WirdKind.KHATMA && khatma?.finished != null) return@mapNotNull null
            goals(kind).waiting(day)?.let { (next, weekdays) -> WirdLater(kind, next, weekdays) }
        }
    val surahs =
        surahs.keys.sorted().mapNotNull { surah ->
            val waiting = surahs[surah].orEmpty().waiting(day) ?: return@mapNotNull null
            WirdLater(WirdKind.SURAH, waiting.first, waiting.second, surah)
        }
    return (plans + surahs).sortedBy { it.day }
}

/** The first day after [day] these goals ask for, and their days of the week; `null` when [day] itself is one. */
private fun List<WirdGoal>.waiting(day: Int): Pair<Int, List<Int>>? {
    val latest = lastOrNull()?.takeUnless { it.ended || asks(day) || inForce(day)?.unit == WirdUnit.OPEN }
    // One that is still to begin waits for its first day, however far that is.
    val from = maxOf(day + 1, latest?.from ?: return null)
    return (from until from + DAYS_IN_WEEK).firstOrNull { asks(it) }?.let { next ->
        val amounts = inForce(next)?.amounts.orEmpty()
        next to amounts.indices.filter { amounts[it] > 0 }
    }
}

/** The day as one. */
val WirdOn.whole: WirdWhole
    get() = stands.whole(paused)

internal fun List<WirdStand>.whole(paused: Boolean): WirdWhole {
    val asked = filter { it.target > 0 && it.state != WirdState.PAUSED }
    val done = asked.count { it.state == WirdState.DONE }
    val state =
        when {
            asked.isNotEmpty() && done == asked.size -> WirdState.DONE
            paused -> WirdState.PAUSED
            asked.any { it.pending } -> WirdState.DUE
            asked.any { it.value > 0 } -> WirdState.PART
            asked.isNotEmpty() -> WirdState.MISSED
            any { it.state == WirdState.OPEN } -> WirdState.OPEN
            any { it.state == WirdState.REST } -> WirdState.REST
            else -> WirdState.NONE
        }
    return WirdWhole(state, done, asked.size, share(asked))
}

/** How much of [asked] was read. An open wird asks for nothing, so any reading is all of a day that has no other. */
private fun List<WirdStand>.share(asked: List<WirdStand>): Double =
    when {
        asked.isNotEmpty() -> asked.sumOf { minOf(1.0, it.value / it.target.toDouble()) } / asked.size
        any { it.state == WirdState.OPEN && it.value > 0 } -> 1.0
        else -> 0.0
    }
