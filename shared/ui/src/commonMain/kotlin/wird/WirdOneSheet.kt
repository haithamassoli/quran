package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdItem
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.goalOn
import com.haithamassoli.aywabayan.core.wird.prayerPages
import com.haithamassoli.aywabayan.core.wird.surahDays
import com.haithamassoli.aywabayan.core.wird.surahPages
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.QuietButton
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.navigation.WirdEditRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_tune
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_by_hand
import com.haithamassoli.aywabayan.ui.resources.wird_edit_one
import com.haithamassoli.aywabayan.ui.resources.wird_fact_amount
import com.haithamassoli.aywabayan.ui.resources.wird_fact_days
import com.haithamassoli.aywabayan.ui.resources.wird_fact_end
import com.haithamassoli.aywabayan.ui.resources.wird_fact_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_fact_prayer
import com.haithamassoli.aywabayan.ui.resources.wird_fact_read
import com.haithamassoli.aywabayan.ui.resources.wird_go_on
import com.haithamassoli.aywabayan.ui.resources.wird_hand_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_next_on
import com.haithamassoli.aywabayan.ui.resources.wird_read
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import com.haithamassoli.aywabayan.ui.resources.wird_surah_read
import com.haithamassoli.aywabayan.ui.resources.wird_surah_unread
import com.haithamassoli.aywabayan.ui.resources.wird_today
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** One of the wirds: how it is planned, how far today is, and everything the reader can do with it. */
@Composable
internal fun OneSheet(
    now: WirdShown,
    one: WirdOne,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
    open: (WirdSheet) -> Unit,
    close: () -> Unit,
) {
    if (one !in now.current) {
        // Given up on another device meanwhile. Left open, it would come back with the wird.
        val currentClose by rememberUpdatedState(close)
        LaunchedEffect(Unit) { currentClose() }
        return
    }
    val agenda = now.agenda(now.today)
    val item = agenda.items.find { it.stand.one == one }
    val later = agenda.later.find { it.kind == one.kind && it.surah == one.surah }
    // Under the facts, a phone on its side would not show the buttons.
    val sideways = LocalWindowShape.current.sideways
    val act =
        @Composable {
            // Before the day a khatma begins on, reading is not counted for it.
            if (one.kind != WirdKind.KHATMA || now.today >= (now.khatma?.from ?: now.today)) {
                OneActs(now, one, item?.stand, send, open, close) {
                    close()
                    doors.read(now.goOn(one))
                }
            }
            QuietButton(
                stringResource(Res.string.wird_edit_one),
                {
                    close()
                    doors.open(WirdEditRoute(one.kind, one.surah))
                },
                icon = Res.drawable.ic_tune,
            )
        }
    WirdSheetFrame(
        one.name(),
        item?.let { it.stand.saidOn(now.today, now.today)?.let { said -> spoken(dayName(now.today, now.today), said) } }
            ?: later?.let { stringResource(Res.string.wird_next_on, dayLabel(it.day, now.today)) }
            ?: stringResource(Res.string.wird_rest),
        close,
        lead = { if (sideways) act() },
    ) {
        RoundGroup {
            for ((label, value) in now.facts(one, item)) FactRow(label, value)
        }
        if (!sideways) act()
    }
}

/** Going on with it, and saying what was read away from the app: an amount, or for a surah that it was read. */
@Composable
private fun OneActs(
    now: WirdShown,
    one: WirdOne,
    stand: WirdStand?,
    send: (WirdCommand) -> Unit,
    open: (WirdSheet) -> Unit,
    close: () -> Unit,
    read: () -> Unit,
) {
    val verb = if ((stand?.value ?: 0) > 0 && stand?.pending == true) Res.string.wird_go_on else Res.string.wird_read
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(
            stringResource(verb),
            read,
            Modifier.weight(1f).fillMaxHeight(),
            icon = Res.drawable.ic_menu_book,
        )
        if (one.kind != WirdKind.SURAH) {
            SecondaryButton(
                stringResource(
                    if (one.kind ==
                        WirdKind.TAFSIR
                    ) {
                        Res.string.wird_hand_tafsir
                    } else {
                        Res.string.wird_by_hand
                    },
                ),
                { open(WirdSheet.Hand(now.today, one.kind)) },
                Modifier.weight(1f).fillMaxHeight(),
            )
        } else if (stand != null) {
            MarkSurah(stand, now.on.read, send, close)
        }
    }
}

/** The other way a surah is done: read away from the app. What was read in the app has nothing to take back. */
@Composable
private fun RowScope.MarkSurah(
    stand: WirdStand,
    read: WirdDay,
    send: (WirdCommand) -> Unit,
    close: () -> Unit,
) {
    val surah = stand.surah ?: return
    val mark = rememberSurahMark(send)
    if (surah in read.surahs) return
    val marked = surah in read.handSurahs
    SecondaryButton(
        stringResource(if (marked) Res.string.wird_surah_unread else Res.string.wird_surah_read),
        {
            mark(read.day, surah, !marked)
            // The way to undo it is said over the screen, and would lie on the sheet.
            close()
        },
        Modifier.weight(1f).fillMaxHeight(),
    )
}

/** Its plan, and how far today and a khatma are. */
@Composable
private fun WirdShown.facts(
    one: WirdOne,
    item: WirdItem?,
): List<Pair<StringResource, String>> {
    val stand = item?.stand
    val goal = record.goalOn(one.kind, today)
    val days = if (one.surah == null) goal?.amounts.orEmpty().daysAsked else record.surahDays(one.surah, today)
    return listOfNotNull(
        // What is left of it is in the pages, and what was read in the row under this.
        item?.takeIf { it.first != null }?.let { Res.string.wird_today to it.portion() },
        stand?.takeIf { it.pending && it.value > 0 }?.let { Res.string.wird_fact_read to it.line() },
        amount(one)?.let { Res.string.wird_fact_amount to it },
        // An hour and a few pages a day can be any number a day of the week: the amount is then of the whole week.
        days.takeIf { it.isNotEmpty() }?.let { Res.string.wird_fact_days to daysText(it) },
        // A hint and nothing more: the day asks for the whole of it, whenever it is read.
        stand
            ?.takeIf { it.pages && it.surah == null }
            ?.let { prayerPages(it.target) }
            ?.let { Res.string.wird_fact_prayer to counted(it, PageForms) },
    ) + if (one.kind == WirdKind.KHATMA) khatmaFacts() else emptyList()
}

@Composable
private fun WirdShown.khatmaFacts(): List<Pair<StringResource, String>> =
    listOfNotNull(
        khatma?.let { Res.string.wird_fact_khatma to progressText(it.read, it.pages, pages = true) },
        khatma?.run { end ?: expected }?.let { Res.string.wird_fact_end to dateText(it, today) },
    )

@Composable
private fun WirdShown.amount(one: WirdOne): String? {
    // In what it was planned: a juz a day is not the same pages every day.
    val portion = record.khatma?.takeIf { one.kind == WirdKind.KHATMA }?.run { khatmaPortion(rate, quarters) }
    return when {
        one.surah != null -> counted(surahPages(one.surah).count(), PageForms)
        portion != null -> stringResource(Res.string.wird_a_day, counted(portion.count, portion.unit.forms))
        else -> asks(one)
    }
}

/** The weekdays with an amount, 0 for Sunday. */
private val List<Int>.daysAsked: Set<Int> get() = indices.filter { this[it] > 0 }.toSet()
