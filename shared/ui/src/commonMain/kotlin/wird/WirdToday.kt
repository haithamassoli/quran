package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.wird.WirdAgenda
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdItem
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.surahPage
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.navigation.WirdReadLink
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_back_today
import com.haithamassoli.aywabayan.ui.resources.wird_day_add
import com.haithamassoli.aywabayan.ui.resources.wird_none_now
import com.haithamassoli.aywabayan.ui.resources.wird_resume
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/**
 * «اليوم»: the week, and the wirds of one [day] of it, which is today until the reader chooses another. In one column
 * everything is one under the other. Where the window is wide the [second] part is what there is to read, beside the
 * week and what is seldom needed: a phone on its side shows both without scrolling.
 */
@Composable
internal fun ColumnScope.WirdTodaySection(
    now: WirdShown,
    day: Int,
    byPrayer: Boolean,
    second: Boolean,
    today: TodayDoors,
) {
    if (now.wirds.isEmpty()) {
        if (!second) Quiet(stringResource(Res.string.wird_none_now))
        return
    }
    val wide = LocalWindowShape.current.wide
    val agenda = remember(now, day) { now.agenda(day) }
    val stops = rememberStops(now, byPrayer && day == now.today)
    if (!second) {
        WeekStrip(now, day, today.choose)
        if (day == now.today) TodayHead(now, byPrayer, today) else DayHead(agenda, now.today)
    }
    if (second == wide) {
        Column(Modifier.fadesInOn(day to byPrayer), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                day != now.today -> {
                    DayRows(agenda, now.today, today.open)
                }

                stops.isNotEmpty() -> {
                    PrayerStops(now, stops, today)
                    OpenRows(now, agenda, today)
                }

                else -> {
                    TodayRows(now, today)
                }
            }
        }
    }
    if (second != wide) {
        if (day == now.today) TodayRest(now, stops.isNotEmpty(), today) else DayActs(day, now.today, today)
    }
    // The last of all in both layouts, so that turning the phone does not close what is open over it.
    if (second && day == now.today) ReminderOffer(now)
}

/** The wirds of today, one like the other. The first still to read has the button that stands out. */
@Composable
private fun TodayRows(
    now: WirdShown,
    today: TodayDoors,
) {
    val items = now.agenda(now.today).items
    val hifz = now.hifz
    // «حفظي» goes under what is done as any other once it is done.
    val at = if (hifz?.pending == true) items.count { it.stand.state != WirdState.DONE } else items.size
    val rows: List<WirdItem?> = if (hifz == null) items else items.take(at) + null + items.drop(at)
    val next = items.indexOfFirst { it.stand.pending }
    JoinedRows(rows.withIndex().toList()) { (index, item), shape ->
        if (item != null) {
            TodayRow(now, item, shape, filled = index == next, today)
        } else if (hifz != null) {
            HifzRow(hifz, now.on.paused, shape, filled = next < 0, Res.drawable.ic_hifz, today.doors.hifz)
        }
    }
}

/** The wirds without an amount, which has no parts to lay out: they are for any hour, under the prayers. */
@Composable
private fun OpenRows(
    now: WirdShown,
    agenda: WirdAgenda,
    today: TodayDoors,
) {
    JoinedRows(agenda.items.filter { it.stand.state == WirdState.OPEN }) { item, shape ->
        TodayRow(now, item, shape, filled = false, today)
    }
}

/** What there is to do on a day that is not today. */
@Composable
private fun DayActs(
    day: Int,
    today: Int,
    to: TodayDoors,
) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (day < today) {
            SecondaryButton(
                stringResource(Res.string.wird_day_add),
                { to.open(WirdSheet.Day(day)) },
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        SecondaryButton(
            stringResource(Res.string.wird_back_today),
            { to.choose(today) },
            Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

/** The one thing to do that has no row of its own, under the thumb. */
@Composable
internal fun wirdFoot(
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
): (@Composable ColumnScope.() -> Unit)? =
    when {
        now.on.paused -> {
            { PrimaryButton(stringResource(Res.string.wird_resume), { send(WirdCommand.Resume) }) }
        }

        now.wirds.isEmpty() -> {
            { CustomWird(doors) }
        }

        else -> {
            null
        }
    }

/** A khatma and a surah go on from their own page; the other wirds from wherever the reader is. */
internal fun WirdShown.goOn(one: WirdOne): AppLink {
    val page =
        if (one.surah == null) {
            khatma?.next.takeIf { one.kind == WirdKind.KHATMA }
        } else {
            record.surahPage(one.surah, today)
        }
    return WirdReadLink(page, tafsir = one.kind == WirdKind.TAFSIR)
}
