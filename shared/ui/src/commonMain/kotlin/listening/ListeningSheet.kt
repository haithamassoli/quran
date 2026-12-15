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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.reciterLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_aurora
import com.haithamassoli.aywabayan.ui.resources.listening_background
import com.haithamassoli.aywabayan.ui.resources.listening_done
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_download_percent
import com.haithamassoli.aywabayan.ui.resources.listening_downloads
import com.haithamassoli.aywabayan.ui.resources.listening_dunes
import com.haithamassoli.aywabayan.ui.resources.listening_ink
import com.haithamassoli.aywabayan.ui.resources.listening_reciter
import com.haithamassoli.aywabayan.ui.resources.listening_sky
import com.haithamassoli.aywabayan.ui.resources.listening_sky_detail
import com.haithamassoli.aywabayan.ui.resources.listening_streaming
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
import com.haithamassoli.aywabayan.ui.resources.study_close
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal enum class ListeningSheet(
    val title: StringResource,
) {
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

private val ListeningBackground.label: StringResource
    get() =
        when (this) {
            ListeningBackground.SKY -> Res.string.listening_sky
            ListeningBackground.AURORA -> Res.string.listening_aurora
            ListeningBackground.DUNES -> Res.string.listening_dunes
            ListeningBackground.INK -> Res.string.listening_ink
        }

/** Present choices in the app theme while the immersive scene remains visible behind the sheet. */
@Composable
internal fun ListeningOptions(
    sheet: ListeningSheet,
    state: ListeningState,
    controller: ListeningController,
    dismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = dismiss,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(sheet.title),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                // A list is closed without a choice; settings are done, kept as they are.
                val close = if (sheet == ListeningSheet.SURAHS) Res.string.study_close else Res.string.listening_done
                TextButton(onClick = dismiss) { Text(stringResource(close)) }
            }
            if (sheet == ListeningSheet.SURAHS) {
                // A lazy list of its own: it cannot sit in the scrolling column of the other sheets.
                SurahList(state, controller) {
                    controller.selectSurah(it)
                    dismiss()
                }
            } else {
                Settings(sheet, state, controller, dismiss)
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
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (sheet) {
            ListeningSheet.TIMER -> {
                Timers(state, controller) {
                    controller.setTimer(it)
                    dismiss()
                }
            }

            ListeningSheet.VOICE -> {
                SpeedChoices(state.speed, controller::setSpeed)
                HorizontalDivider(color = AyWaBayanThemeTokens.colors.separator)
                Reciters(state) {
                    controller.selectReciter(it)
                    dismiss()
                }
            }

            ListeningSheet.BACKGROUND -> {
                Backgrounds(state) {
                    controller.setBackground(it)
                    dismiss()
                }
            }

            ListeningSheet.DOWNLOADS -> {
                ListeningDownloads(state, controller)
            }

            ListeningSheet.SURAHS -> {}
        }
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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(timer.label),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    textAlign = TextAlign.Center,
                )
                val note =
                    when (timer) {
                        SleepTimer.OFF -> stringResource(Res.string.listening_timer_continues)
                        SleepTimer.END_SURAH -> "${state.key.surahInfo.nameArabic} · ${ayahsLeft(left)}"
                        else -> stringResource(Res.string.listening_timer_minutes, timer.minutes.toArabicIndicDigits())
                    }
                Text(note, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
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

/** Each voice with where it comes from: the device, a download under way, or the network. */
@Composable
private fun Reciters(
    state: ListeningState,
    choose: (Reciter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.listening_reciter),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmallEmphasized,
        )
        Column(
            Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            Reciter.entries.forEachIndexed { index, reciter ->
                val selected = reciter == state.reciter
                val name = stringResource(reciterLabel(reciter.id))
                val source = (state.downloads[reciter] ?: DownloadState()).source()
                SegmentedListItem(
                    selected = selected,
                    onClick = { choose(reciter) },
                    shapes = ListItemDefaults.segmentedShapes(index, Reciter.entries.size),
                    leadingContent = { InitialTile(reciterInitial(name), selected) },
                    trailingContent = { RadioButton(selected, onClick = null) },
                    supportingContent = {
                        Text(
                            when (source) {
                                VoiceSource.Offline -> {
                                    stringResource(Res.string.listening_download_complete)
                                }

                                is VoiceSource.Downloading -> {
                                    stringResource(
                                        Res.string.listening_download_percent,
                                        source.percent.toArabicIndicDigits(),
                                    )
                                }

                                VoiceSource.Streaming -> {
                                    stringResource(Res.string.listening_streaming)
                                }
                            },
                            color = if (source == VoiceSource.Offline) noteAccent(selected) else noteColor(selected),
                        )
                    },
                    colors = optionColors(),
                ) {
                    Text(name, style = MaterialTheme.typography.titleMediumEmphasized)
                }
            }
        }
    }
}

/** A letter or a number in front of a row: a rounded square while chosen, a circle otherwise. */
@Composable
internal fun InitialTile(
    text: String,
    selected: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(44.dp)
            .clearAndSetSemantics {}
            .background(
                if (selected) scheme.primary else scheme.surfaceVariant,
                if (selected) RoundedCornerShape(14.dp) else CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 1,
        )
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
        Text(stringResource(Res.string.listening_sky_detail), style = MaterialTheme.typography.bodyMedium)
        Options(ListeningBackground.entries, state.background, { it.label }, choose) {
            ListeningBackdrop(it, state.sky, Modifier.size(66.dp, 54.dp).clip(MaterialTheme.shapes.medium))
        }
    }
}

/** One choice out of a few, as a list of separate pieces whose chosen one is rounder than the others. */
@Composable
private fun <T> Options(
    entries: List<T>,
    selected: T,
    label: (T) -> StringResource,
    select: (T) -> Unit,
    thumbnail: (@Composable (T) -> Unit)? = null,
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        entries.forEachIndexed { index, entry ->
            SegmentedListItem(
                selected = entry == selected,
                onClick = { select(entry) },
                shapes = ListItemDefaults.segmentedShapes(index, entries.size),
                leadingContent = thumbnail?.let { { it(entry) } },
                trailingContent = { RadioButton(entry == selected, onClick = null) },
                colors = optionColors(),
            ) {
                Text(stringResource(label(entry)))
            }
        }
    }
}
