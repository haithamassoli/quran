package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdNext
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.nextSurah
import com.haithamassoli.aywabayan.core.wird.surahPage
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.navigation.WirdEditRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdReadLink
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.wird_by_hand
import com.haithamassoli.aywabayan.ui.resources.wird_continue
import com.haithamassoli.aywabayan.ui.resources.wird_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_again
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_done
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_starts
import com.haithamassoli.aywabayan.ui.resources.wird_next
import com.haithamassoli.aywabayan.ui.resources.wird_none_now
import com.haithamassoli.aywabayan.ui.resources.wird_part_done
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_paused_open
import com.haithamassoli.aywabayan.ui.resources.wird_paused_until
import com.haithamassoli.aywabayan.ui.resources.wird_resume
import com.haithamassoli.aywabayan.ui.resources.wird_surah_read
import com.haithamassoli.aywabayan.ui.resources.wird_surah_unread
import org.jetbrains.compose.resources.stringResource

/** What leads today: the first of its portions, large, or why there is none. */
@Composable
internal fun WirdTodayMain(
    now: WirdShown,
    doors: WirdDoors,
    open: (WirdSheet) -> Unit,
) {
    val main = now.on.main
    val khatma = now.khatma
    if (khatma?.finished != null) FinishedKhatma(khatma.whole) { doors.open(WirdEditRoute(WirdKind.KHATMA)) }
    val next = remember(now) { now.record.nextSurah(now.today) }
    when {
        now.on.paused -> Paused(now)
        main != null -> WirdHero(now, main, open)
        khatma != null && khatma.finished == null -> ComingKhatma(khatma.from, now.today)
        next != null -> NextSurah(next, now.today)
        khatma == null -> Quiet(stringResource(Res.string.wird_none_now))
    }
}

/** What comes under it, or beside it where the window is wide: there its week too, which leaves the height to the ring. */
@Composable
internal fun WirdTodayRest(
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
    open: (WirdSheet) -> Unit,
) {
    if (now.wirds.isEmpty()) return
    val main = now.on.main
    now.late?.let { late -> LateKhatma(late, now.today) { open(WirdSheet.Late) } }
    if (LocalWindowShape.current.wide && main != null && !now.on.paused) RoundCard { WirdWeek(now, main.one, open) }
    OtherWirds(now, send, doors, open)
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

        now.wirds.isEmpty() -> {
            { CustomWird(doors) }
        }

        main == null -> {
            null
        }

        else -> {
            {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        stringResource(Res.string.wird_continue),
                        { doors.read(now.goOn(main)) },
                        Modifier.weight(1f).fillMaxHeight(),
                        icon = Res.drawable.ic_menu_book,
                    )
                    if (main.kind == WirdKind.SURAH) {
                        MarkSurah(main, now.on.read, send)
                    } else if (main.kind != WirdKind.TAFSIR) {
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

/** A khatma and a surah go on from their own page; the other wirds from wherever the reader is. */
internal fun WirdShown.goOn(stand: WirdStand): AppLink {
    val surah = stand.surah
    val page =
        if (surah ==
            null
        ) {
            khatma?.next.takeIf { stand.kind == WirdKind.KHATMA }
        } else {
            record.surahPage(surah, today)
        }
    return WirdReadLink(page, tafsir = stand.kind == WirdKind.TAFSIR)
}

/** The other way a surah is done: read away from the app. What was read in the app has nothing to take back. */
@Composable
private fun RowScope.MarkSurah(
    stand: WirdStand,
    read: WirdDay,
    send: (WirdCommand) -> Unit,
) {
    val surah = stand.surah ?: return
    val mark = rememberSurahMark(send)
    if (surah in read.surahs) return
    val marked = surah in read.handSurahs
    SecondaryButton(
        stringResource(if (marked) Res.string.wird_surah_unread else Res.string.wird_surah_read),
        { mark(read.day, surah, !marked) },
        Modifier.fillMaxHeight(),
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
private fun ComingKhatma(
    from: Int,
    today: Int,
) {
    Banner(
        stringResource(Res.string.wird_khatma),
        stringResource(Res.string.wird_khatma_starts, dayLabel(from, today)),
    )
}

/** A day without a wird of its own, while a surah waits for hers. */
@Composable
private fun NextSurah(
    next: WirdNext,
    today: Int,
) {
    Banner(stringResource(Res.string.wird_next, surahTitle(next.surah)), dayLabel(next.day, today))
}

@Composable
private fun FinishedKhatma(
    whole: Boolean,
    again: () -> Unit,
) {
    Banner(stringResource(if (whole) Res.string.wird_khatma_done else Res.string.wird_part_done)) {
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
    RoundCard(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
        if (line != null) Text(line, style = MaterialTheme.typography.bodyLarge)
        actions()
    }
}
