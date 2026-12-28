package com.haithamassoli.aywabayan.ui.wird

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdOutlook
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.wirdOutlook
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.hifz.ConfirmDialog
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.PrimaryButton
import com.haithamassoli.aywabayan.ui.hifz.Quiet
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
import com.haithamassoli.aywabayan.ui.resources.wird_note_drops
import com.haithamassoli.aywabayan.ui.resources.wird_save
import com.haithamassoli.aywabayan.ui.resources.wird_surah
import com.haithamassoli.aywabayan.ui.resources.wird_surah_days
import com.haithamassoli.aywabayan.ui.resources.wird_surah_from
import com.haithamassoli.aywabayan.ui.resources.wird_today
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * A wird by the reader's own measure, all of it on one page: «ورد مخصص», filled in from [template] when there is one, or
 * the wird of [one] to change. What it comes to stands at the foot, over the button that saves it.
 */
@Composable
internal fun WirdCustomScreen(
    doors: WirdDoors,
    one: WirdOne? = null,
    template: WirdTemplate? = null,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val title = one?.title() ?: stringResource(Res.string.wird_custom)
    if (now == null) {
        HifzScaffold(title, doors.back) {}
        return
    }
    var draft by rememberSerializable { mutableStateOf(draftOf(now, one, template)) }
    val command = draft.command(now)
    val outlook = remember(now, command) { wirdOutlook(now.record, command, now.today) }
    val then = if (one == null) doors.made else doors.back
    HifzScaffold(
        title,
        doors.back,
        foot = {
            outlook?.let { Comes(now, draft, it, changed = one == null) }
            SaveWird(outlook?.drops == true, draft.complete) { viewModel.send(command, then) }
        },
    ) {
        if (one == null) {
            ConnectedChoices(
                CustomKinds.map { stringResource(it.label) },
                CustomKinds.indexOf(draft.kind),
                { draft = draft.copy(kind = CustomKinds[it]) },
            )
        }
        when (draft.kind) {
            WirdKind.KHATMA -> KhatmaForm(now, draft.khatma) { draft = draft.copy(khatma = it) }
            WirdKind.SURAH -> SurahForm(now, draft.surah, one == null) { draft = draft.copy(surah = it) }
            WirdKind.READING -> GoalForm(draft.kind, draft.reading) { draft = draft.copy(reading = it) }
            WirdKind.TAFSIR -> GoalForm(draft.kind, draft.tafsir) { draft = draft.copy(tafsir = it) }
        }
        if (one != null && one in now.current) {
            EndWird(one.kind) {
                val surah = one.surah
                val end = if (surah == null) WirdCommand.End(one.kind) else WirdCommand.Surah(surah, emptySet())
                viewModel.send(end, doors.back)
            }
        }
    }
}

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
private fun SaveWird(
    drops: Boolean,
    enabled: Boolean,
    save: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    PrimaryButton(stringResource(Res.string.wird_save), { if (drops) asking = true else save() }, enabled = enabled)
    if (asking) {
        ConfirmDialog(
            stringResource(Res.string.wird_khatma_again),
            stringResource(Res.string.wird_note_drops),
            stringResource(Res.string.wird_begin),
            stringResource(Res.string.saved_cancel),
            { asking = false },
            {
                asking = false
                save()
            },
        )
    }
}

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
                val from =
                    if (outlook.from ==
                        today
                    ) {
                        stringResource(Res.string.wird_today)
                    } else {
                        dayLabel(outlook.from, today)
                    }
                stringResource(Res.string.wird_surah_from, counted(outlook.target, PageForms), from)
            }

            WirdKind.KHATMA -> {
                end?.let {
                    val pages = counted(outlook.target, formsAfter(pages = true))
                    stringResource(Res.string.wird_khatma_by, dateText(it, today), pages)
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

/** Which surah, where it can still be chosen, and its days. */
@Composable
private fun SurahForm(
    now: WirdShown,
    draft: SurahDraft,
    chosen: Boolean,
    change: (SurahDraft) -> Unit,
) {
    HifzGroup {
        if (chosen) {
            ChoiceRow(Res.string.wird_surah, draft.surah, 1..TOTAL_SURAHS, { surahName(it) }) {
                change(draft.of(it, now))
            }
        }
        DaysRow(Res.string.wird_surah_days, draft.weekdays) { change(draft.copy(weekdays = it)) }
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
