package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdOutlook
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.wirdOutlook
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.ConfirmDialog
import com.haithamassoli.aywabayan.ui.hifz.HifzPanes
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.Weekdays
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.wird_begin
import com.haithamassoli.aywabayan.ui.resources.wird_by_prayer
import com.haithamassoli.aywabayan.ui.resources.wird_custom
import com.haithamassoli.aywabayan.ui.resources.wird_edit_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_edit_reading
import com.haithamassoli.aywabayan.ui.resources.wird_edit_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_again
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_by
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_by_portion
import com.haithamassoli.aywabayan.ui.resources.wird_note_drops
import com.haithamassoli.aywabayan.ui.resources.wird_save
import com.haithamassoli.aywabayan.ui.resources.wird_surah
import com.haithamassoli.aywabayan.ui.resources.wird_surah_days
import com.haithamassoli.aywabayan.ui.resources.wird_surah_from
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * A wird by the reader's own measure, all of it on one page: «ورد مخصص», filled in from [template] when there is one,
 * or the wird of [one] to change; a new khatma goes on from the page [at]. What it comes to stands at the foot, over
 * the button that saves it.
 */
@Composable
internal fun WirdCustomScreen(
    doors: WirdDoors,
    one: WirdOne? = null,
    template: WirdTemplate? = null,
    at: Int? = null,
    remind: Boolean = false,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val title = one?.title() ?: stringResource(Res.string.wird_custom)
    if (now == null) {
        HifzScaffold(title, doors.back) {}
        return
    }
    var draft by rememberSerializable { mutableStateOf(draftOf(now, one, template, at)) }
    val command = draft.command(now)
    val outlook = remember(now, command) { wirdOutlook(now.record, command, now.today) }
    val then = if (one == null) doors.made else doors.back
    val save = {
        if (remind) remindOfWirds()
        viewModel.send(command, then)
    }
    // Out here, as the foot is another one when the phone is turned.
    var asking by rememberSaveable { mutableStateOf(false) }
    HifzPanes(
        title,
        doors.back,
        header =
            if (one == null) {
                {
                    ConnectedChoices(
                        CustomKinds.map { stringResource(it.label) },
                        CustomKinds.indexOf(draft.kind),
                        { draft = draft.copy(kind = CustomKinds[it]) },
                    )
                }
            } else {
                null
            },
        foot = {
            CustomFoot(
                outlook?.let { { Comes(now, draft, it, changed = one == null) } },
                draft.complete,
            ) { if (outlook?.drops == true) asking = true else save() }
        },
        first = { DraftPart(now, draft, one, second = false) { draft = it } },
        second = {
            if (draft.kind == WirdKind.KHATMA) KhatmaDays(now, command)
            DraftPart(now, draft, one, second = true) { draft = it }
            if (one != null && one in now.current) {
                EndWird(one.kind) {
                    val surah = one.surah
                    val end = if (surah == null) WirdCommand.End(one.kind) else WirdCommand.Surah(surah, emptySet())
                    viewModel.send(end, doors.back)
                }
            }
        },
    )
    if (asking) AskToDrop({ asking = false }, save)
}

/** What the wird comes to over the button that saves it, or beside it on a phone on its side, which has no height. */
@Composable
private fun ColumnScope.CustomFoot(
    comes: (@Composable () -> Unit)?,
    enabled: Boolean,
    save: () -> Unit,
) {
    val button =
        @Composable { PrimaryButton(stringResource(Res.string.wird_save), save, enabled = enabled) }
    if (comes != null && LocalWindowShape.current.sideways) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { comes() }
            Box(Modifier.weight(1f)) { button() }
        }
    } else {
        comes?.invoke()
        button()
    }
}

/** The form of the kind that is chosen: how much, then of what and when, which is the [second] part. */
@Composable
private fun DraftPart(
    now: WirdShown,
    draft: WirdDraft,
    one: WirdOne?,
    second: Boolean,
    change: (WirdDraft) -> Unit,
) {
    when (draft.kind) {
        WirdKind.KHATMA -> {
            val khatma = { form: KhatmaDraft -> change(draft.copy(khatma = form)) }
            if (second) KhatmaPart(now, draft.khatma, khatma) else KhatmaAmount(now, draft.khatma, khatma)
        }

        WirdKind.SURAH -> {
            SurahForm(now, draft.surah, one == null, second) { change(draft.copy(surah = it)) }
        }

        WirdKind.READING -> {
            GoalPart(draft.kind, draft.reading, second) { change(draft.copy(reading = it)) }
        }

        WirdKind.TAFSIR -> {
            GoalPart(draft.kind, draft.tafsir, second) { change(draft.copy(tafsir = it)) }
        }
    }
}

@Composable
private fun GoalPart(
    kind: WirdKind,
    draft: GoalDraft,
    second: Boolean,
    change: (GoalDraft) -> Unit,
) = if (second) GoalDays(draft, change) else GoalAmount(kind, draft, change)

@Composable
private fun WirdOne.title(): String =
    when (kind) {
        WirdKind.READING -> stringResource(Res.string.wird_edit_reading)
        WirdKind.TAFSIR -> stringResource(Res.string.wird_edit_tafsir)
        WirdKind.KHATMA -> stringResource(Res.string.wird_edit_khatma)
        WirdKind.SURAH -> name()
    }

/** Another part of the mushaf is another khatma: that the place in this one goes is asked before it does. */
@Composable
private fun AskToDrop(
    close: () -> Unit,
    save: () -> Unit,
) = ConfirmDialog(
    stringResource(Res.string.wird_khatma_again),
    stringResource(Res.string.wird_note_drops),
    stringResource(Res.string.wird_begin),
    stringResource(Res.string.saved_cancel),
    close,
    {
        close()
        save()
    },
)

/** What the draft comes to, in a line or two: [changed] says too when it takes the place of a wird there is. */
@Composable
private fun Comes(
    now: WirdShown,
    draft: WirdDraft,
    outlook: WirdOutlook,
    changed: Boolean,
) {
    val end = outlook.end
    val today = now.today
    val said =
        when (draft.kind) {
            WirdKind.READING -> {
                weekText(now, draft.kind, draft.reading)
            }

            WirdKind.TAFSIR -> {
                weekText(now, draft.kind, draft.tafsir)
            }

            WirdKind.SURAH -> {
                val pages = counted(outlook.target, PageForms)
                stringResource(Res.string.wird_surah_from, pages, comingDay(outlook.from, today))
            }

            WirdKind.KHATMA -> {
                end?.let {
                    val portion = draft.khatma.asked
                    if (draft.khatma.dated || portion.unit == KhatmaUnit.PAGES) {
                        val pages = counted(outlook.target, formsAfter(pages = true))
                        stringResource(Res.string.wird_khatma_by, dateText(it, today), pages)
                    } else {
                        // The first juz is of 21 pages and the next of 20: the unit says what every day has.
                        val amount = counted(portion.count, portion.unit.forms)
                        stringResource(Res.string.wird_khatma_by_portion, dateText(it, today), amount)
                    }
                }
            }
        }
    val prayer =
        outlook.prayer?.let {
            stringResource(
                Res.string.wird_by_prayer,
                counted(it, formsAfter(pages = true)),
            )
        }
    val note = if (changed || outlook.drops) outlook.note() else outlook.pausedNote()
    val lines = listOfNotNull(said, prayer, note)
    if (lines.isNotEmpty()) Quiet(lines.joinToString("\n"))
}

/** Which surah, where it can still be chosen, and its days: under it, or beside it where the window is wide. */
@Composable
private fun SurahForm(
    now: WirdShown,
    draft: SurahDraft,
    chosen: Boolean,
    second: Boolean,
    change: (SurahDraft) -> Unit,
) {
    val apart = chosen && LocalWindowShape.current.wide
    if (second && !apart) return
    RoundGroup {
        if (chosen && !second) {
            ChoiceRow(Res.string.wird_surah, draft.surah, 1..TOTAL_SURAHS, { surahName(it) }) {
                change(draft.of(it, now))
            }
        }
        if (second == apart) {
            DaysRow(Res.string.wird_surah_days, draft.weekdays) { change(draft.copy(weekdays = it)) }
        }
    }
}

/** A row whose value is chosen from a list over it. */
@Composable
internal fun ChoiceRow(
    title: StringResource,
    value: Int,
    values: IntRange,
    label: @Composable (Int) -> String,
    change: (Int) -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = { Choice(value, values, label, change) },
    ) { Text(stringResource(title)) }
}

@Composable
internal fun DaysRow(
    title: StringResource,
    weekdays: Set<Int>,
    change: (Set<Int>) -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        supportingContent = { Weekdays(weekdays, change) },
    ) { Text(stringResource(title)) }
}

private val CustomKinds = listOf(WirdKind.KHATMA, WirdKind.SURAH, WirdKind.READING, WirdKind.TAFSIR)
