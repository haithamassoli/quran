package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.ui.hifz.HifzCard
import com.haithamassoli.aywabayan.ui.hifz.PrimaryButton
import com.haithamassoli.aywabayan.ui.hifz.Quiet
import com.haithamassoli.aywabayan.ui.hifz.SecondaryButton
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.navigation.WirdKhatmaRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdReadLink
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.wird_by_hand
import com.haithamassoli.aywabayan.ui.resources.wird_continue
import com.haithamassoli.aywabayan.ui.resources.wird_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_again
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_done
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_starts
import com.haithamassoli.aywabayan.ui.resources.wird_none_now
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_paused_open
import com.haithamassoli.aywabayan.ui.resources.wird_paused_until
import com.haithamassoli.aywabayan.ui.resources.wird_resume
import org.jetbrains.compose.resources.stringResource

/** Today's portions: the first of them large, with its week, and the others under it. */
@Composable
internal fun ColumnScope.WirdToday(
    now: WirdShown,
    send: (WirdCommand, () -> Unit) -> Unit,
    doors: WirdDoors,
    open: (WirdSheet) -> Unit,
) {
    val main = now.on.main
    val change: (WirdCommand) -> Unit = { send(it) {} }
    if (now.khatma?.finished != null) FinishedKhatma { doors.open(WirdKhatmaRoute) }
    when {
        now.on.paused -> Paused(now)
        main != null -> WirdHero(now, main, open)
        now.khatma?.let { it.finished == null } == true -> ComingKhatma(now)
        now.khatma == null -> Quiet(stringResource(Res.string.wird_none_now))
    }
    if (now.kinds.isEmpty()) {
        WirdChoices(now, WirdKind.entries, change, doors)
        return
    }
    OtherWirds(now, doors, open)
    ReminderOffer(now)
}

/** The one thing to do now, under the thumb, and what was read away from the app beside it. */
@Composable
internal fun wirdFoot(
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
    open: (WirdSheet) -> Unit,
): (@Composable ColumnScope.() -> Unit)? {
    val main = now.on.main
    return when {
        now.on.paused -> {
            { PrimaryButton(stringResource(Res.string.wird_resume), { send(WirdCommand.Resume) }) }
        }

        main == null -> {
            null
        }

        else -> {
            {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        stringResource(Res.string.wird_continue),
                        { doors.read(now.goOn(main.kind)) },
                        Modifier.weight(1f).fillMaxHeight(),
                        icon = Res.drawable.ic_menu_book,
                    )
                    if (main.kind != WirdKind.TAFSIR) {
                        SecondaryButton(
                            stringResource(Res.string.wird_by_hand),
                            { open(WirdSheet.Hand(now.today, main.kind)) },
                            Modifier.fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

/** A khatma goes on from its own page; the other wirds from wherever the reader is. */
internal fun WirdShown.goOn(kind: WirdKind): AppLink =
    WirdReadLink(khatma?.next.takeIf { kind == WirdKind.KHATMA }, tafsir = kind == WirdKind.TAFSIR)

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
private fun ComingKhatma(now: WirdShown) {
    val khatma = now.khatma ?: return
    Banner(
        stringResource(Res.string.wird_khatma),
        stringResource(Res.string.wird_khatma_starts, dayLabel(khatma.from, now.today)),
    )
}

@Composable
private fun FinishedKhatma(again: () -> Unit) {
    Banner(stringResource(Res.string.wird_khatma_done)) {
        TextButton(onClick = again) { Text(stringResource(Res.string.wird_khatma_again)) }
    }
}

/** A day the ring would say nothing of, in words: an empty one would look like a debt. */
@Composable
private fun Banner(
    title: String,
    line: String? = null,
    actions: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    HifzCard(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
        if (line != null) Text(line, style = MaterialTheme.typography.bodyLarge)
        actions()
    }
}
