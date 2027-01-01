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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_timer_15
import com.haithamassoli.aywabayan.ui.resources.listening_timer_30
import com.haithamassoli.aywabayan.ui.resources.listening_timer_60
import com.haithamassoli.aywabayan.ui.resources.listening_timer_continues
import com.haithamassoli.aywabayan.ui.resources.listening_timer_detail
import com.haithamassoli.aywabayan.ui.resources.listening_timer_end
import com.haithamassoli.aywabayan.ui.resources.listening_timer_end_detail
import com.haithamassoli.aywabayan.ui.resources.listening_timer_end_excerpt
import com.haithamassoli.aywabayan.ui.resources.listening_timer_end_excerpt_detail
import com.haithamassoli.aywabayan.ui.resources.listening_timer_finishing
import com.haithamassoli.aywabayan.ui.resources.listening_timer_minutes
import com.haithamassoli.aywabayan.ui.resources.listening_timer_minutes_short
import com.haithamassoli.aywabayan.ui.resources.listening_timer_off
import com.haithamassoli.aywabayan.ui.resources.listening_timer_remaining
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val SleepTimer.label: StringResource
    get() =
        when (this) {
            SleepTimer.OFF -> Res.string.listening_timer_off
            SleepTimer.END_SURAH -> Res.string.listening_timer_end
            SleepTimer.MINUTES_15 -> Res.string.listening_timer_15
            SleepTimer.MINUTES_30 -> Res.string.listening_timer_30
            SleepTimer.MINUTES_60 -> Res.string.listening_timer_60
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

/** When the listening stops by itself. */
@Composable
internal fun Timers(
    state: ListeningState,
    controller: ListeningController,
    choose: (SleepTimer) -> Unit,
) {
    val left = state.ayahsLeft
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                    SleepTimer.END_SURAH -> endNote(state, left)
                    else -> stringResource(Res.string.listening_timer_minutes, timer.minutes.toArabicIndicDigits())
                }
            NamedChoice(stringResource(timer.labelFor(state)), note)
        }
    }
}

/** The surah and its ayahs left; an excerpt repeats some, so it is named by what is recited. */
@Composable
private fun endNote(
    state: ListeningState,
    left: Int,
): String = state.excerpt?.excerpt?.passage() ?: "${state.key.surahInfo.nameArabic} · ${ayahsLeft(left)}"

private fun SleepTimer.labelFor(state: ListeningState) =
    if (this == SleepTimer.END_SURAH && state.excerpt != null) Res.string.listening_timer_end_excerpt else label

/** How much is left, as a ring and in words: minutes, or ayahs to the end of the surah. */
@Composable
private fun TimerStatus(
    state: ListeningState,
    controller: ListeningController,
    left: Int,
) {
    val colors = AyWaBayanThemeTokens.colors
    val minutes = rememberRemainingMinutes(state.timer, controller::remainingMinutes)
    val surah = state.timer == SleepTimer.END_SURAH
    val fraction =
        if (surah) {
            (state.places - state.place).toFloat() / state.places
        } else {
            minutes.toFloat() / state.timer.minutes
        }
    val headline =
        when {
            surah && state.excerpt != null -> stringResource(Res.string.listening_timer_end_excerpt_detail)
            surah -> stringResource(Res.string.listening_timer_end_detail)
            minutes == 0 -> stringResource(Res.string.listening_timer_finishing)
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
                    stringResource(Res.string.listening_timer_minutes_short, minutes.toArabicIndicDigits())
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
