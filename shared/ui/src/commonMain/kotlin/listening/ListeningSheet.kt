package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_background
import com.haithamassoli.aywabayan.ui.resources.listening_background_detail
import com.haithamassoli.aywabayan.ui.resources.listening_downloads
import com.haithamassoli.aywabayan.ui.resources.listening_ink
import com.haithamassoli.aywabayan.ui.resources.listening_pattern
import com.haithamassoli.aywabayan.ui.resources.listening_pick_surahs
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_all
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_all_note
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_detail
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_off
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_off_note
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_reciter
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_reciter_note
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_surah
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_surah_note
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle_title
import com.haithamassoli.aywabayan.ui.resources.listening_sky
import com.haithamassoli.aywabayan.ui.resources.listening_surah_colors
import com.haithamassoli.aywabayan.ui.resources.listening_surahs_title
import com.haithamassoli.aywabayan.ui.resources.listening_timer
import com.haithamassoli.aywabayan.ui.resources.listening_timer_15
import com.haithamassoli.aywabayan.ui.resources.listening_timer_30
import com.haithamassoli.aywabayan.ui.resources.listening_timer_60
import com.haithamassoli.aywabayan.ui.resources.listening_timer_continues
import com.haithamassoli.aywabayan.ui.resources.listening_timer_detail
import com.haithamassoli.aywabayan.ui.resources.listening_timer_end
import com.haithamassoli.aywabayan.ui.resources.listening_timer_end_detail
import com.haithamassoli.aywabayan.ui.resources.listening_timer_finishing
import com.haithamassoli.aywabayan.ui.resources.listening_timer_minutes
import com.haithamassoli.aywabayan.ui.resources.listening_timer_minutes_short
import com.haithamassoli.aywabayan.ui.resources.listening_timer_off
import com.haithamassoli.aywabayan.ui.resources.listening_timer_remaining
import com.haithamassoli.aywabayan.ui.resources.listening_voice
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal enum class ListeningSheet(
    val title: StringResource,
) {
    SHUFFLE(Res.string.listening_shuffle_title),
    TIMER(Res.string.listening_timer),
    VOICE(Res.string.listening_voice),
    BACKGROUND(Res.string.listening_background),
    DOWNLOADS(Res.string.listening_downloads),
    SURAHS(Res.string.listening_surahs_title),
}

internal val SleepTimer.label: StringResource
    get() =
        when (this) {
            SleepTimer.OFF -> Res.string.listening_timer_off
            SleepTimer.END_SURAH -> Res.string.listening_timer_end
            SleepTimer.MINUTES_15 -> Res.string.listening_timer_15
            SleepTimer.MINUTES_30 -> Res.string.listening_timer_30
            SleepTimer.MINUTES_60 -> Res.string.listening_timer_60
        }

internal val ListeningShuffle.label: StringResource
    get() =
        when (this) {
            ListeningShuffle.OFF -> Res.string.listening_shuffle_off
            ListeningShuffle.SURAH -> Res.string.listening_shuffle_surah
            ListeningShuffle.RECITER -> Res.string.listening_shuffle_reciter
            ListeningShuffle.ALL -> Res.string.listening_shuffle_all
        }

/** What a draw takes in, and what it leaves as it is. */
private val ListeningShuffle.note: StringResource
    get() =
        when (this) {
            ListeningShuffle.OFF -> Res.string.listening_shuffle_off_note
            ListeningShuffle.SURAH -> Res.string.listening_shuffle_surah_note
            ListeningShuffle.RECITER -> Res.string.listening_shuffle_reciter_note
            ListeningShuffle.ALL -> Res.string.listening_shuffle_all_note
        }

private val ListeningBackground.label: StringResource
    get() =
        when (this) {
            ListeningBackground.SURAH -> Res.string.listening_surah_colors
            ListeningBackground.SKY -> Res.string.listening_sky
            ListeningBackground.PATTERN -> Res.string.listening_pattern
            ListeningBackground.INK -> Res.string.listening_ink
        }

/**
 * The choices in a sheet over the screen that opened it. The listening screen wraps it in [ListeningSheetTheme], and
 * the reader's recitation row leaves it in the app's theme: its colours, the content's and the scrim's come from the
 * theme around it.
 */
@Composable
internal fun ListeningOptions(
    sheet: ListeningSheet,
    state: ListeningState,
    controller: ListeningController,
    dismiss: () -> Unit,
    openDownloads: (() -> Unit)? = null,
) {
    val picker = rememberSurahPicking()
    ModalSheet(
        onDismiss = dismiss,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        // Said outright: the default follows the container only for a colour of the scheme, and on Android the
        // system bars' icons are made light or dark from it.
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = AyWaBayanThemeTokens.colors.dialogScrim,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = picker.reciter == null),
    ) {
        // The system's back goes where the arrow does.
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = picker.reciter != null,
            onBackCompleted = picker::back,
        )
        OptionsContent(
            sheet,
            state,
            controller,
            picker,
            dismiss,
            openDownloads,
            Modifier.padding(bottom = 16.dp),
        )
    }
}

/**
 * The title and the choices: in a sheet or in a pane of its own.
 *
 * @param close what ends the title: the ✕ of a pane, which cannot be pulled down as a sheet is.
 */
@Composable
internal fun OptionsContent(
    sheet: ListeningSheet,
    state: ListeningState,
    controller: ListeningController,
    picker: SurahPicking,
    dismiss: () -> Unit,
    openDownloads: (() -> Unit)?,
    modifier: Modifier = Modifier,
    close: @Composable () -> Unit = {},
) {
    val scroll = rememberScrollState()
    val field = rememberTextFieldState()
    val place = remember(scroll, field) { DownloadsPlace(scroll, field, state.downloads) }
    val picking = picker.reciter
    Column(modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        // The lists of surahs are lazy ones of their own: they cannot sit in the scrolling column of the others.
        when {
            picking != null -> {
                SheetTitle(
                    stringResource(Res.string.listening_pick_surahs),
                    start = { BackButton(picker::back) },
                    action = close,
                )
                VoiceLine(picking)
                SurahPicker(picking, state, controller)
            }

            sheet == ListeningSheet.SURAHS -> {
                SheetTitle(stringResource(sheet.title), action = close)
                VoiceLine(state.reciter)
                SurahList(state, controller) {
                    controller.chooseSurah(it)
                    dismiss()
                }
            }

            else -> {
                SheetTitle(stringResource(sheet.title), action = close)
                if (sheet == ListeningSheet.DOWNLOADS) {
                    ListeningDownloads(state, controller, place, openDownloads, picker::open)
                } else {
                    Settings(sheet, state, controller, dismiss)
                }
            }
        }
    }
}

@Composable
private fun Settings(
    sheet: ListeningSheet,
    state: ListeningState,
    controller: ListeningController,
    dismiss: () -> Unit,
) {
    if (sheet == ListeningSheet.VOICE) {
        // The speed and the reciters side by side on a phone on its side, where the list would start below the fold.
        val sideways = LocalWindowShape.current.sideways
        SheetColumns(
            gap = 14.dp,
            columnGap = 24.dp,
            first = {
                SpeedChoices(state.speed, controller::setSpeed, compact = sideways)
                if (!sideways) HorizontalDivider(color = AyWaBayanThemeTokens.colors.separator)
            },
            second = {
                Reciters(state) {
                    controller.selectReciter(it)
                    dismiss()
                }
            },
        )
        return
    }
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (sheet) {
            ListeningSheet.SHUFFLE -> {
                Shuffles(state.shuffle) {
                    controller.setShuffle(it)
                    dismiss()
                }
            }

            ListeningSheet.TIMER -> {
                Timers(state, controller) {
                    controller.setTimer(it)
                    dismiss()
                }
            }

            ListeningSheet.BACKGROUND -> {
                Backgrounds(state) {
                    controller.setBackground(it)
                    dismiss()
                }
            }

            ListeningSheet.VOICE, ListeningSheet.SURAHS, ListeningSheet.DOWNLOADS -> {}
        }
    }
}

/** Each draw, and the order of the mushaf after them. Choosing the running draw again draws anew. */
private val shuffleOrder = ListeningShuffle.entries - ListeningShuffle.OFF + ListeningShuffle.OFF

@Composable
private fun Shuffles(
    chosen: ListeningShuffle,
    choose: (ListeningShuffle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(Res.string.listening_shuffle_detail), style = MaterialTheme.typography.bodyMedium)
        ChoiceGrid(
            shuffleOrder,
            chosen,
            columns = 2,
            choose = choose,
            minHeight = 72.dp,
            reselectable = true,
        ) { shuffle -> NamedChoice(stringResource(shuffle.label), stringResource(shuffle.note)) }
    }
}

/** A choice over what it means, in a [ChoiceGrid]. */
@Composable
private fun NamedChoice(
    name: String,
    note: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name, style = MaterialTheme.typography.titleMediumEmphasized, textAlign = TextAlign.Center)
        Text(note, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

/** The presets by length, the end of the surah after them, and none across the whole width. */
private val timerOrder =
    listOf(
        SleepTimer.MINUTES_15,
        SleepTimer.MINUTES_30,
        SleepTimer.MINUTES_60,
        SleepTimer.END_SURAH,
        SleepTimer.OFF,
    )

@Composable
private fun Timers(
    state: ListeningState,
    controller: ListeningController,
    choose: (SleepTimer) -> Unit,
) {
    val left = state.key.surahInfo.ayahCount - state.key.ayah
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (state.timer == SleepTimer.OFF) {
            Text(stringResource(Res.string.listening_timer_detail), style = MaterialTheme.typography.bodyMedium)
        } else {
            TimerStatus(state, controller, left)
        }
        // Choosing the running timer again starts its time over.
        ChoiceGrid(
            timerOrder,
            state.timer,
            columns = 2,
            choose = choose,
            minHeight = 72.dp,
            reselectable = true,
        ) { timer ->
            val note =
                when (timer) {
                    SleepTimer.OFF -> stringResource(Res.string.listening_timer_continues)
                    SleepTimer.END_SURAH -> "${state.key.surahInfo.nameArabic} · ${ayahsLeft(left)}"
                    else -> stringResource(Res.string.listening_timer_minutes, timer.minutes.toArabicIndicDigits())
                }
            NamedChoice(stringResource(timer.label), note)
        }
    }
}

/** How much is left, as a ring and in words: minutes, or ayahs to the end of the surah. */
@Composable
private fun TimerStatus(
    state: ListeningState,
    controller: ListeningController,
    left: Int,
) {
    val colors = AyWaBayanThemeTokens.colors
    val minutes = rememberRemainingMinutes(controller, state.timer)
    val surah = state.timer == SleepTimer.END_SURAH
    val fraction =
        if (surah) {
            left.toFloat() / state.key.surahInfo.ayahCount
        } else {
            (minutes ?: 0).toFloat() / state.timer.minutes
        }
    val headline =
        when {
            surah -> stringResource(Res.string.listening_timer_end_detail)
            minutes == null || minutes == 0 -> stringResource(Res.string.listening_timer_finishing)
            else -> stringResource(Res.string.listening_timer_remaining, minutes.toArabicIndicDigits())
        }
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.secondaryGroupedBackground, RoundedCornerShape(24.dp))
            .padding(14.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The words beside it say the same.
        Box(Modifier.size(84.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.matchParentSize(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                if (surah) {
                    left.toArabicIndicDigits()
                } else {
                    stringResource(Res.string.listening_timer_minutes_short, (minutes ?: 0).toArabicIndicDigits())
                },
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(headline, style = MaterialTheme.typography.titleMediumEmphasized)
            Text(
                if (surah) ayahsLeft(left) else stringResource(Res.string.listening_timer_detail),
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** The second line of a row. A chosen row keeps its own content colour, which its container was made for. */
@Composable
internal fun noteColor(selected: Boolean) =
    if (selected) MaterialTheme.colorScheme.onPrimaryContainer else AyWaBayanThemeTokens.colors.secondaryText

/** A second line worth noticing: the voice is on the device, or the surah is under way. */
@Composable
internal fun noteAccent(selected: Boolean) =
    if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary

@Composable
internal fun optionColors() =
    ListItemDefaults.segmentedColors(
        containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        contentColor = AyWaBayanThemeTokens.colors.text,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

@Composable
private fun Backgrounds(
    state: ListeningState,
    choose: (ListeningBackground) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(Res.string.listening_background_detail), style = MaterialTheme.typography.bodyMedium)
        // Separate pieces, whose chosen one is rounder than the others.
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            ListeningBackground.entries.forEachIndexed { index, background ->
                val selected = background == state.background
                SegmentedListItem(
                    selected = selected,
                    onClick = { choose(background) },
                    shapes = ListItemDefaults.segmentedShapes(index, ListeningBackground.entries.size),
                    leadingContent = {
                        ListeningBackdrop(
                            background,
                            state.sky,
                            state.key.surah,
                            Modifier.size(66.dp, 54.dp).clip(MaterialTheme.shapes.medium),
                        )
                    },
                    trailingContent = { RadioButton(selected, onClick = null) },
                    colors = optionColors(),
                ) {
                    Text(stringResource(background.label))
                }
            }
        }
    }
}
