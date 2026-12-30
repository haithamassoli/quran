package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.reminders.part
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdItem
import com.haithamassoli.aywabayan.core.wird.WirdKhatma
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdLater
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import com.haithamassoli.aywabayan.core.wird.readOn
import com.haithamassoli.aywabayan.core.wird.secondsByHand
import com.haithamassoli.aywabayan.core.wird.surahSeen
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.whole
import com.haithamassoli.aywabayan.core.wird.wirdAgendas
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_done
import com.haithamassoli.aywabayan.ui.resources.wird_legend_done
import com.haithamassoli.aywabayan.ui.resources.wird_of_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_offer_open
import com.haithamassoli.aywabayan.ui.resources.wird_open_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import com.haithamassoli.aywabayan.ui.resources.wird_surah_done
import com.haithamassoli.aywabayan.ui.resources.wird_surah_due

/** The week of [local] from its first day, and the days after today. The day itself is the record's own. */
internal suspend fun WirdWords.cards(
    record: WirdRecord,
    local: Int,
): List<WirdCardDay> {
    val today = record.today(local)
    val ahead = wirdAgendas(record, today..local + DAYS_AHEAD, today, planned = false).associateBy { it.day }
    if (ahead.values.all { it.items.isEmpty() && it.later.isEmpty() }) return emptyList()
    return (weekStart(local)..local + DAYS_AHEAD).map { day ->
        // A day lived twice on a trip shows the later one's reading, where the next minutes are counted too.
        val agenda = ahead[if (day == local) today else day]
        val whole = agenda?.whole ?: wirdOn(record, day, today).whole
        val paused = whole.state == WirdState.PAUSED
        WirdCardDay(
            day = day,
            state = whole.state.id,
            done = whole.done,
            asked = whole.asked,
            share = whole.share,
            finished = say(Res.string.wird_done),
            note = say(if (paused) Res.string.wird_paused else Res.string.wird_rest),
            rows =
                agenda.takeIf { day >= local }?.run {
                    // The counts of a widget stay with the date it was pressed on.
                    items.map { row(it, record, this.day, record.readOn(day).taps) } +
                        later.map { row(it, record, day) }
                } ?: emptyList(),
        )
    }
}

private suspend fun WirdWords.row(
    item: WirdItem,
    record: WirdRecord,
    day: Int,
    taps: WirdTaps,
): WirdCardRow {
    val read = record.readOn(day)
    val stand = item.stand
    val surah = stand.surah
    val timed = stand.kind == WirdKind.READING && !stand.pages
    val button = buttonOf(stand, read, taps)
    return WirdCardRow(
        id = idOf(stand.kind, surah),
        name = nameOf(stand.kind, surah),
        state = stand.state.id,
        value = stand.value,
        target = stand.target,
        first = item.first ?: 0,
        last = item.last ?: 0,
        whole = wholeOf(stand),
        detail =
            if (stand.state == WirdState.OPEN) {
                say(if (stand.pages) Res.string.wird_open_pages else Res.string.wird_open_minutes)
            } else {
                say(Res.string.wird_of_minutes, counted(stand.target, formsAfter(stand.pages)))
            },
        finished = say(if (surah != null) Res.string.wird_surah_done else Res.string.wird_legend_done),
        tap = button.tap,
        step = if (stand.pages) 1 else MINUTES_A_TAP,
        tapped = button.tapped,
        tappedBack = button.tappedBack,
        byHand = button.byHand,
        seconds = if (timed) read.readSeconds else 0,
        pageSeconds = if (timed) record.secondsByHand(day) else 0,
        seen = surah?.let { record.surahSeen(it, day) } ?: 0,
        part = stand.part,
    ).of(record.khatma)
}

/** What the wird asks for before any of it is read. */
private suspend fun WirdWords.wholeOf(stand: WirdStand): String =
    when {
        stand.state == WirdState.PAUSED -> say(Res.string.wird_pause)
        stand.surah != null -> say(Res.string.wird_surah_due)
        stand.state == WirdState.OPEN -> say(Res.string.wird_offer_open)
        else -> counted(stand.target, formsOf(stand.pages))
    }

/** What the button of a wird counts, the counts of it that the record has taken in, and what is there by hand. */
private class CardButton(
    val tap: String,
    val tapped: Int,
    val tappedBack: Int,
    val byHand: Int,
)

private fun buttonOf(
    stand: WirdStand,
    read: WirdDay,
    taps: WirdTaps,
): CardButton {
    val surah = stand.surah
    return when {
        surah != null -> {
            CardButton(surahTap(surah), taps.surahs[surah] ?: 0, 0, if (surah in read.handSurahs) 1 else 0)
        }

        stand.kind == WirdKind.TAFSIR -> {
            CardButton(TAFSIR, taps.tafsir, taps.tafsirBack, read.handTafsir)
        }

        stand.pages -> {
            // Pages added before the khatma began, or read in the app since, are not its to take back.
            val byHand = if (stand.kind == WirdKind.KHATMA) read.hand.size else read.handPages
            CardButton(PAGES, taps.pages, taps.pagesBack, byHand)
        }

        else -> {
            CardButton(MINUTES, taps.minutes, taps.minutesBack, read.handMinutes)
        }
    }
}

/** A wird that [today] does not ask for: a widget of its own still says when it comes. */
private suspend fun WirdWords.row(
    later: WirdLater,
    record: WirdRecord,
    today: Int,
): WirdCardRow {
    val on = dayName(later.day, today)
    return WirdCardRow(
        id = idOf(later.kind, later.surah),
        name = nameOf(later.kind, later.surah),
        state = WirdState.REST.id,
        value = 0,
        target = 0,
        first = 0,
        last = 0,
        whole = on,
        detail = on,
        finished = on,
        tap = "",
        step = 0,
        tapped = 0,
        tappedBack = 0,
        // On its day off its pages can still be added and taken back in another wird, which moves the days after.
        byHand = if (later.kind == WirdKind.KHATMA) record.readOn(today).hand.size else 0,
        seconds = 0,
        pageSeconds = 0,
        seen = 0,
        part = "",
    ).of(record.khatma)
}

/** The row of the [khatma] with where that begins and ends, on its days off too; any other as it is. */
private fun WirdCardRow.of(khatma: WirdKhatma?) =
    if (khatma == null || id != idOf(WirdKind.KHATMA, null)) {
        this
    } else {
        copy(since = khatma.from, left = khatma.left, end = khatma.last)
    }

/** «khatma», «surah:18»: what a row of the widget is called on every day. */
internal fun idOf(
    kind: WirdKind,
    surah: Int? = null,
): String = listOfNotNull(kind.name.lowercase(), surah).joinToString(":")

private val WirdState.id get() = name.lowercase()

private const val MINUTES_A_TAP = 5
