package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.wird.MINUTES_IN_DAY
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdFinished
import com.haithamassoli.aywabayan.core.wird.WirdGoal
import com.haithamassoli.aywabayan.core.wird.WirdKhatma
import com.haithamassoli.aywabayan.core.wird.WirdNow
import com.haithamassoli.aywabayan.core.wird.surahsWhole

// What is left of the daily portions when two devices changed them (SyncMerges.kt has the rule).

internal fun SyncKind.Both<WirdGoalsRow>.mergedGoals(): WirdGoalsRow {
    fun <T> later(
        of: (WirdGoalsRow) -> List<T>,
        from: (T) -> Int,
    ): List<T> {
        val before = base?.let(of)
        val mine = of(local)
        val theirs = of(remote)
        return when (before) {
            mine -> theirs

            theirs -> mine

            // Two versions of one day: the one of the account on the first meeting, the one in the reader's hand after.
            else -> (if (met) theirs + mine else mine + theirs).associateBy(from).values.sortedBy(from)
        }
    }

    val goalDay: (WirdGoal) -> Int = { it.from }
    return WirdGoalsRow(
        reading = later({ it.reading }, goalDay),
        tafsir = later({ it.tafsir }, goalDay),
        khatmaDays = later({ it.khatmaDays }, goalDay),
        // Each on its own: «الكهف» set on the phone and «الملك» on the tablet are both kept.
        surahs =
            (local.surahs.keys + remote.surahs.keys)
                .associateWith { surah -> later({ it.surahs[surah].orEmpty() }, goalDay) }
                .filterValues { it.isNotEmpty() },
        pauses = later({ it.pauses }) { it.from },
    )
}

/** What a day of it has: one of these alone, taken from the other device, would be a plan nobody made. */
private val WirdKhatma.amount get() = Triple(end, rate, quarters)

private fun WirdKhatma.same(other: WirdKhatma?) =
    other != null && from == other.from && first == other.first && last == other.last

internal fun SyncKind.Both<WirdKhatma>.mergedKhatma(): WirdKhatma {
    if (!local.same(remote)) {
        val (kept, left) = if (keepsLocalKhatma()) local to remote else remote to local
        left.finished?.let { day ->
            val key = Kinds.wirdFinished.prefix
            val before = here[key]?.let(Kinds.wirdFinished::decode).orEmpty()
            others[key] = Kinds.wirdFinished.encode(finished(before + WirdFinished(left.from, day, left.pages)))
        }
        return kept
    }
    val base = base?.takeIf { local.same(it) }
    val planned = if (base != null && local.amount != base.amount) local else remote
    val whole = planned.copy(read = threeWay(base?.read.orEmpty(), local.read, remote.read), finished = null)
    return whole.copy(finished = if (whole.left == 0) lastDayOfReading() else null)
}

/** Of two khatmas: the one begun since both had the same; of two before that, the one under way, then the longer read. */
private fun SyncKind.Both<WirdKhatma>.keepsLocalKhatma(): Boolean =
    when {
        base != null && local.same(base) -> false
        base != null && remote.same(base) -> true
        base != null -> local.from > remote.from
        (local.finished == null) != (remote.finished == null) -> local.finished == null
        else -> local.read.size > remote.read.size
    }

private fun SyncKind.Both<WirdKhatma>.lastDayOfReading(): Int =
    listOfNotNull(local.finished, remote.finished).minOrNull()
        ?: here.keys
            .mapNotNull { it.substringAfter(Kinds.wirdDay.prefix, "").toIntOrNull() }
            .fold(local.from, ::maxOf)

internal fun finished(all: List<WirdFinished>): List<WirdFinished> =
    all.distinctBy { it.from to it.day }.sortedBy { it.day }

/** A set each side added to and took from. */
internal fun <T> threeWay(
    base: Set<T>,
    local: Set<T>,
    remote: Set<T>,
): Set<T> = remote + (local - base) - (base - local)

/**
 * A day read on two devices is the sum of what each added since they last agreed. On the first meeting there is nothing
 * to tell apart what each read from what one of them carried over in a backup, so the larger count stands: less than
 * was read, never twice.
 */
internal fun SyncKind.Both<WirdDayRow>.mergedWirdDay(): WirdDayRow {
    val mine = local.read
    val theirs = remote.read
    val before = base?.read ?: WirdDay(mine.day)
    val seenMine = local.now?.seen.orEmpty()
    val seenTheirs = remote.now?.seen.orEmpty()
    val seenBefore = base?.now?.seen.orEmpty()
    val twice = ((seenMine - seenBefore) intersect (seenTheirs - seenBefore)).size
    val seen = seenMine + seenTheirs
    val hand = threeWay(before.hand, mine.hand, theirs.hand)
    // Marked by hand on one and read in the app on the other: as on one device, it is the page read that counts.
    val confirmed = (hand intersect seen).size
    // Read or taken back on both since, a page went off the count of each.
    val offTwice = ((before.hand - mine.hand) intersect (before.hand - theirs.hand)).size
    val byHand =
        if (met) {
            theirs.handPages + mine.handPages - before.handPages + offTwice
        } else {
            maxOf(mine.handPages, theirs.handPages)
        }

    fun count(of: (WirdDay) -> Int): Int =
        if (met) (of(theirs) + of(mine) - of(before)).coerceAtLeast(0) else maxOf(of(mine), of(theirs))

    // A page read on both is one page.
    fun pages(
        twice: Int,
        of: (WirdDay) -> Int,
    ): Int {
        if (!met) return count(of)
        val added = minOf(of(mine) - of(before), of(theirs) - of(before)).coerceAtLeast(0)
        return (count(of) - minOf(twice, added)).coerceAtLeast(0)
    }
    val taken = threeWay(base?.taken.orEmpty(), local.taken, remote.taken)
    val takenTwice = ((local.taken - base?.taken.orEmpty()) intersect (remote.taken - base?.taken.orEmpty())).size
    val read =
        WirdDay(
            day = mine.day,
            seconds = count { it.seconds },
            tafsir = count { it.tafsir },
            pages = maxOf(pages(twice) { it.pages }, seen.size),
            handPages = (byHand - confirmed).coerceAtLeast(0),
            handMinutes = count { it.handMinutes }.coerceAtMost(MINUTES_IN_DAY),
            handTafsir = count { it.handTafsir }.coerceAtMost(MINUTES_IN_DAY),
            pace = if (theirs.pace == before.pace) mine.pace else theirs.pace,
            // By its pages where both know them: ten marked by hand here and nine there are the same ones of the khatma.
            khatma =
                if (local.tellsTaken && remote.tellsTaken) {
                    taken.size
                } else {
                    pages(maxOf(twice + confirmed, takenTwice)) { it.khatma }
                },
            hand = hand - seen,
            asked = maxOf(mine.asked, theirs.asked),
            // Half of one read on each device is all of it.
            surahs = mine.surahs + theirs.surahs + surahsWhole(seen, seen),
            handSurahs = threeWay(before.handSurahs, mine.handSurahs, theirs.handSurahs),
        )
    val ahead = local.now?.ahead.orEmpty() + remote.now?.ahead.orEmpty()
    return WirdDayRow(read, WirdNow(seen, ahead, taken).takeUnless { local.now == null && remote.now == null })
}

private val WirdDayRow.taken get() = (now ?: WirdNow()).taken(read)

/** Whether it is told which pages the day took for the khatma: the app before this one only kept how many. */
private val WirdDayRow.tellsTaken get() = taken.size == read.khatma
