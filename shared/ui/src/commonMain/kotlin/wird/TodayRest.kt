package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Shape
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdLater
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.whole
import com.haithamassoli.aywabayan.ui.designsystem.components.CardShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_in_days
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_starts
import com.haithamassoli.aywabayan.ui.resources.wird_other_days
import org.jetbrains.compose.resources.stringResource

/** What today does not ask for: a khatma that is late or has ended, the wirds of other days, and one more. */
@Composable
internal fun TodayRest(
    now: WirdShown,
    inStops: Boolean,
    today: TodayDoors,
) {
    // One that rests today is in none of the stops, and its way in is still looked for here.
    val hifz = now.hifz?.takeIf { inStops && (it.paused || it.total == 0) }
    if (hifz != null) HifzRow(hifz, quiet = false, CardShape, filled = false, Res.drawable.ic_hifz, today.doors.hifz)
    now.late?.let { late -> LateKhatma(late, now.today) { today.open(WirdSheet.Late) } }
    val khatma = now.khatma
    val finished = khatma?.finished
    if (finished != null && finished != now.today) FinishedKhatma(khatma.whole, today.doors)
    val later = now.agenda(now.today).later
    if (later.isNotEmpty()) {
        SectionTitle(Res.string.wird_other_days)
        JoinedRows(later) { wird, shape -> LaterRow(now, wird, shape, today) }
    }
    // A pause has one thing to do, which is to end it. In words: a + alone would add what was read.
    if (!now.on.paused) AddWirdRow(today.doors, CardShape)
}

/** A wird that waits for its day. In this week the day itself is shown, as the strip has it. */
@Composable
private fun LaterRow(
    now: WirdShown,
    wird: WirdLater,
    shape: Shape,
    today: TodayDoors,
) {
    val one = WirdOne(wird.kind, wird.surah)
    val begins = now.khatma?.from?.takeIf { wird.kind == WirdKind.KHATMA && it > now.today }
    WirdRow(
        one.name(),
        if (begins == null) {
            daysText(wird.weekdays.toSet())
        } else {
            stringResource(Res.string.wird_khatma_starts, dayLabel(begins, now.today))
        },
        shape,
        onClick = {
            if (now.week.any { it.day == wird.day }) today.choose(wird.day) else today.open(WirdSheet.One(one))
        },
        icon = one.kind.icon,
        // A khatma to come names its day already.
    ) { if (begins == null) Hint(untilText(wird.day, now.today)) }
}

/** «غدًا», «بعد ٣ أيام», and the date of a day further off. */
@Composable
private fun untilText(
    day: Int,
    today: Int,
): String =
    if (day - today in 2..DAYS_NAMED) {
        stringResource(Res.string.wird_in_days, counted(day - today, DayForms))
    } else {
        dayLabel(day, today)
    }
