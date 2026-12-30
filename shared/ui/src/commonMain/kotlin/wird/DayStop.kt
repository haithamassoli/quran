package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.reminders.part
import com.haithamassoli.aywabayan.core.reminders.surahTime
import com.haithamassoli.aywabayan.core.wird.WirdPart
import com.haithamassoli.aywabayan.core.wird.surahsOn
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.wirdPrayers
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.alert_prayers
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.wird_after_prayer
import com.haithamassoli.aywabayan.ui.resources.wird_legend_done
import com.haithamassoli.aywabayan.ui.resources.wird_prayers_hint
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** What is suggested after one [prayer], 0 for Fajr, «حفظي» among it. */
internal class DayStop(
    val prayer: Int,
    val parts: List<WirdPart>,
    val hifz: HifzToday?,
) {
    val done: Boolean get() = parts.all { it.done } && hifz?.pending != true
}

/**
 * Today over the prayers that have something of it; empty when there is nothing to lay out. «حفظي» comes after Fajr,
 * when the mind is clearest, unless it asks for nothing today.
 *
 * @param surahs the prayer a surah is read after, by its number.
 */
internal fun WirdShown.stops(surahs: Map<Int, Int>): List<DayStop> =
    wirdPrayers(record, today, surahs)
        .map { stop -> DayStop(stop.prayer, stop.parts, hifz.takeIf { stop.prayer == 0 && it?.asks == true }) }
        .filter { it.parts.isNotEmpty() || it.hifz != null }

/** It has a portion today, read or not. */
private val HifzToday.asks: Boolean get() = !paused && total > 0

/** [stops] by the prayers the reader is reminded of their surahs after; none while today is [shown] another way. */
@Composable
internal fun rememberStops(
    now: WirdShown,
    shown: Boolean,
): List<DayStop> {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    return remember(now, settings, shown) {
        if (!shown) return@remember emptyList()
        val times =
            now.record.surahsOn(now.today).mapNotNull { surah ->
                settings.surahTime(surah)?.let { surah to it }
            }
        now.stops(times.mapNotNull { (surah, time) -> time.prayer?.let { surah to it } }.toMap())
    }
}

/** The stops of today one under the other, on a line. One that is done takes a line of its own and no more. */
@Composable
internal fun PrayerStops(
    now: WirdShown,
    stops: List<DayStop>,
    today: TodayDoors,
) {
    val next = stops.indexOfFirst { !it.done }
    Column {
        Quiet(stringResource(Res.string.wird_prayers_hint))
        stops.forEachIndexed { index, stop ->
            Row(Modifier.padding(top = if (index == 0) 12.dp else 0.dp).height(IntrinsicSize.Min)) {
                Rail(stop.done, index == next, last = index == stops.lastIndex)
                Column(
                    Modifier.weight(1f).padding(start = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StopHead(stop)
                    if (!stop.done) StopRows(now, stop, index == next, today)
                }
            }
        }
    }
}

/** The dot of a stop, and the line on to the next. */
@Composable
private fun Rail(
    done: Boolean,
    next: Boolean,
    last: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val line = if (done) scheme.primary else scheme.outlineVariant
    Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(DotSize)
                .background(if (done) scheme.primary else Color.Transparent, CircleShape)
                .border(3.dp, if (done || next) scheme.primary else scheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(16.dp), scheme.onPrimary)
        }
        if (!last) Box(Modifier.width(3.dp).weight(1f).background(line))
    }
}

@Composable
private fun StopHead(stop: DayStop) {
    val prayer = stringArrayResource(Res.array.alert_prayers).getOrElse(stop.prayer) { "" }
    val names =
        stop.parts.map { it.one.name() } + listOfNotNull(stop.hifz).map { stringResource(Res.string.hifz_title) }
    val done = stringResource(Res.string.wird_legend_done)
    FlowRow(
        Modifier
            .heightIn(min = DotSize)
            .semantics(mergeDescendants = true) {
                heading()
                // The check of the line is for the eye alone.
                if (stop.done) stateDescription = done
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.wird_after_prayer, prayer),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        if (stop.done) Hint(names.joinToString("، "))
    }
}

/** What is still to read after a prayer. Any part goes on from the same place: the day has one count of each wird. */
@Composable
private fun StopRows(
    now: WirdShown,
    stop: DayStop,
    next: Boolean,
    today: TodayDoors,
) {
    val first = stop.parts.indexOfFirst { !it.done }
    JoinedRows(stop.parts.withIndex().toList() + listOfNotNull(stop.hifz).map { null }) { row, shape ->
        if (row == null) {
            stop.hifz?.let { HifzRow(it, quiet = false, shape, next && first < 0, icon = null, today.doors.hifz) }
        } else {
            val (index, part) = row
            val name = part.one.name()
            WirdRow(name, part.portion(), shape, onClick = { today.open(WirdSheet.One(part.one)) }) {
                if (part.done) {
                    DoneMark()
                } else {
                    ReadButton(name, now.begun(part.one), filled = next && index == first) {
                        today.doors.read(now.goOn(part.one))
                    }
                }
            }
        }
    }
}

private val WirdPart.one: WirdOne get() = WirdOne(kind, surah)

private fun WirdShown.begun(one: WirdOne): Boolean = on.stands.any { it.one == one && it.value > 0 }

@Composable
private fun WirdPart.portion(): String =
    listOfNotNull(counted(amount, formsOf(pages)), rangeText(first, last, amount)).joinToString(" · ")

private val DotSize = 26.dp
