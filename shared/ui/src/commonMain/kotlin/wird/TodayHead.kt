package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.wird.WirdAgenda
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.whole
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.navigation.WirdEditRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_as_list
import com.haithamassoli.aywabayan.ui.resources.wird_as_prayers
import com.haithamassoli.aywabayan.ui.resources.wird_day_free
import com.haithamassoli.aywabayan.ui.resources.wird_done_today
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_again
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_done
import com.haithamassoli.aywabayan.ui.resources.wird_offer_open
import com.haithamassoli.aywabayan.ui.resources.wird_part_done
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_paused_open
import com.haithamassoli.aywabayan.ui.resources.wird_paused_until
import org.jetbrains.compose.resources.stringResource

/** What is left of today, and how it is laid out. */
@Composable
internal fun TodayHead(
    now: WirdShown,
    byPrayer: Boolean,
    today: TodayDoors,
) {
    if (now.on.paused) {
        Paused(now)
        return
    }
    val asks = now.on.stands.any { it.target > 0 }
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Heading(
            when {
                now.left > 0 -> counted(now.left, LeftForms)
                asks || now.hifz?.run { total > 0 && !paused } == true -> stringResource(Res.string.wird_done_today)
                now.agenda(now.today).items.isNotEmpty() -> stringResource(Res.string.wird_offer_open)
                else -> stringResource(Res.string.wird_day_free)
            },
            Modifier.padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
        )
        if (asks) {
            ConnectedChoices(
                listOf(stringResource(Res.string.wird_as_list), stringResource(Res.string.wird_as_prayers)),
                if (byPrayer) 1 else 0,
                { today.layOut(it == 1) },
                Modifier.width(SwitchWidth * LocalDensity.current.fontScale.coerceIn(1f, MOST_SWITCH)),
            )
        }
    }
    // The day it ends on it is what there is to say. After that it leads to the next one, under the wirds there are.
    val khatma = now.khatma
    if (khatma?.finished == now.today) FinishedKhatma(khatma.whole, today.doors)
}

/** Another day than today, by its name and its date. */
@Composable
internal fun DayHead(
    agenda: WirdAgenda,
    today: Int,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Heading(dayName(agenda.day, today), Modifier.weight(1f))
        Hint(spoken(dateText(agenda.day, today), agenda.whole.countOn(agenda.day, today)))
    }
}

@Composable
private fun Heading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLargeEmphasized,
    )
}

@Composable
private fun Paused(now: WirdShown) {
    val until = now.on.until
    Banner(
        stringResource(Res.string.wird_paused),
        if (until == null) {
            stringResource(Res.string.wird_paused_open)
        } else {
            stringResource(Res.string.wird_paused_until, dayLabel(until, now.today))
        },
    )
}

@Composable
internal fun FinishedKhatma(
    whole: Boolean,
    doors: WirdDoors,
) {
    Banner(stringResource(if (whole) Res.string.wird_khatma_done else Res.string.wird_part_done)) {
        TextButton(onClick = { doors.open(WirdEditRoute(WirdKind.KHATMA)) }) {
            Text(stringResource(Res.string.wird_khatma_again))
        }
    }
}

/** Something about the wirds that no row of theirs says. */
@Composable
private fun Banner(
    title: String,
    line: String? = null,
    actions: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    RoundCard(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLargeEmphasized)
        if (line != null) Text(line, style = MaterialTheme.typography.bodyLarge)
        actions()
    }
}

/** Both choices in words, as wide as they need beside what is left of the day. */
private val SwitchWidth = 168.dp
private const val MOST_SWITCH = 1.8f
