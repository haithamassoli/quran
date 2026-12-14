package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.reciterLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listen_reader
import com.haithamassoli.aywabayan.ui.resources.listening_aurora
import com.haithamassoli.aywabayan.ui.resources.listening_background
import com.haithamassoli.aywabayan.ui.resources.listening_downloads
import com.haithamassoli.aywabayan.ui.resources.listening_dunes
import com.haithamassoli.aywabayan.ui.resources.listening_ink
import com.haithamassoli.aywabayan.ui.resources.listening_sky
import com.haithamassoli.aywabayan.ui.resources.listening_sky_detail
import com.haithamassoli.aywabayan.ui.resources.listening_timer
import com.haithamassoli.aywabayan.ui.resources.listening_timer_15
import com.haithamassoli.aywabayan.ui.resources.listening_timer_30
import com.haithamassoli.aywabayan.ui.resources.listening_timer_60
import com.haithamassoli.aywabayan.ui.resources.listening_timer_detail
import com.haithamassoli.aywabayan.ui.resources.listening_timer_end
import com.haithamassoli.aywabayan.ui.resources.listening_timer_finishing
import com.haithamassoli.aywabayan.ui.resources.listening_timer_off
import com.haithamassoli.aywabayan.ui.resources.listening_timer_remaining
import com.haithamassoli.aywabayan.ui.resources.study_close
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

internal enum class ListeningSheet(
    val title: StringResource,
) {
    TIMER(Res.string.listening_timer),
    RECITER(Res.string.listen_reader),
    BACKGROUND(Res.string.listening_background),
    DOWNLOADS(Res.string.listening_downloads),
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
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                TextButton(onClick = dismiss) { Text(stringResource(Res.string.study_close)) }
            }
            val group = if (sheet == ListeningSheet.DOWNLOADS) Modifier else Modifier.selectableGroup()
            Column(
                group.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (sheet) {
                    ListeningSheet.TIMER -> {
                        Timers(state.timer, controller) {
                            controller.setTimer(it)
                            dismiss()
                        }
                    }

                    ListeningSheet.RECITER -> {
                        Reciter.entries.forEach { reciter ->
                            Option(reciterLabel(reciter.id), reciter == state.reciter, select = {
                                controller.selectReciter(reciter)
                                dismiss()
                            })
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
                }
            }
        }
    }
}

@Composable
private fun Timers(
    selected: SleepTimer,
    controller: ListeningController,
    choose: (SleepTimer) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(Res.string.listening_timer_detail), style = MaterialTheme.typography.bodyMedium)
        if (selected.minutes > 0) {
            val minutes by produceState(controller.remainingMinutes(), selected) {
                while (true) {
                    delay(1.seconds)
                    value = controller.remainingMinutes()
                }
            }
            minutes?.let {
                val label =
                    if (it == 0) {
                        stringResource(Res.string.listening_timer_finishing)
                    } else {
                        stringResource(Res.string.listening_timer_remaining, it.toArabicIndicDigits())
                    }
                Text(label, color = MaterialTheme.colorScheme.primary)
            }
        }
        SleepTimer.entries.forEach { timer ->
            Option(timer.label, selected == timer, select = { choose(timer) })
        }
    }
}

@Composable
private fun Backgrounds(
    state: ListeningState,
    choose: (ListeningBackground) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(Res.string.listening_sky_detail), style = MaterialTheme.typography.bodyMedium)
        ListeningBackground.entries.forEach { background ->
            Option(background.label, state.background == background, select = { choose(background) }) {
                ListeningBackdrop(background, state.sky, Modifier.size(66.dp, 54.dp).clip(MaterialTheme.shapes.medium))
            }
        }
    }
}

@Composable
private fun Option(
    label: StringResource,
    selected: Boolean,
    select: () -> Unit,
    thumbnail: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = select)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        thumbnail()
        Text(
            stringResource(label),
            Modifier.weight(1f),
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else AyWaBayanThemeTokens.colors.text,
        )
        RadioButton(selected, onClick = null)
    }
}
