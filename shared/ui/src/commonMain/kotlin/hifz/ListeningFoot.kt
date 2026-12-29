package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.QuietButton
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.tonalColors
import com.haithamassoli.aywabayan.ui.reader.ListeningBars
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_back
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_done
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_follows
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_listens
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_stop
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_stop_first
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_tell
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_told
import com.haithamassoli.aywabayan.ui.resources.ic_arrow_down
import com.haithamassoli.aywabayan.ui.resources.ic_study_stop
import com.haithamassoli.aywabayan.ui.resources.recite_cancel
import com.haithamassoli.aywabayan.ui.resources.recite_finishing
import com.haithamassoli.aywabayan.ui.resources.recite_loading
import com.haithamassoli.aywabayan.ui.resources.recite_preparing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * While the microphone listens: where an exam stopped the reader, the way to end the answer, and what the microphone is
 * doing. The place of the voice is on the card; once the reader has scrolled away from it, the way back is here.
 */
@Composable
internal fun ColumnScope.ListeningFoot(
    take: AnswerTake,
    words: AnswerWords,
    follow: AnswerFollow,
) {
    // Not the button's own: it is gone as soon as the way back begins, and would stop it.
    val scope = rememberCoroutineScope()
    val stopped = take.stopped
    val told = take.told?.let(words::placeOf)
    when {
        stopped != null -> ExamStop(stopped, words, take::tell)
        told != null -> ToldWord(words.text(told))
    }
    PrimaryButton(
        stringResource(Res.string.hifz_answer_done),
        take::finish,
        enabled = take.phase == AnswerTake.Phase.LISTENING,
        large = true,
        icon = Res.drawable.ic_study_stop,
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (follow.astray) ComeBack { scope.launch { follow.comeBack() } } else ListeningStatus(take)
        }
        QuietButton(stringResource(Res.string.recite_cancel), take::cancel, Modifier.weight(1f))
    }
}

@Composable
private fun ComeBack(comeBack: () -> Unit) {
    FilledTonalButton(
        onClick = comeBack,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = tonalColors(),
    ) {
        Icon(painterResource(Res.drawable.ic_arrow_down), null, Modifier.size(20.dp))
        Text(
            stringResource(Res.string.hifz_answer_back),
            Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun ListeningStatus(take: AnswerTake) {
    Row(
        Modifier.padding(horizontal = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (take.phase == AnswerTake.Phase.LISTENING) {
            ListeningBars(MaterialTheme.colorScheme.primary, Modifier.size(WaveSize))
        }
        Text(listeningStatus(take), style = MaterialTheme.typography.titleMedium)
    }
}

/** The word an exam gave, until the voice is past it: its place on the card stays under the bar. */
@Composable
private fun ToldWord(word: String) {
    RoundCard(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Hint(stringResource(Res.string.hifz_answer_told))
            QuranText(word, Modifier.weight(1f))
        }
    }
}

@Composable
private fun listeningStatus(take: AnswerTake): String {
    val percent = (take.progress * PERCENT).toInt()
    return when (take.phase) {
        AnswerTake.Phase.LISTENING -> {
            stringResource(if (take.recognized) Res.string.hifz_answer_follows else Res.string.hifz_answer_listens)
        }

        AnswerTake.Phase.FINISHING -> {
            stringResource(Res.string.recite_finishing)
        }

        else -> {
            if (percent in 1 until PERCENT) {
                stringResource(Res.string.recite_loading, percent.toArabicIndicDigits())
            } else {
                stringResource(Res.string.recite_preparing)
            }
        }
    }
}

/** The exam waits: the words before the mistake say where to go back to, and never what comes after them. */
@Composable
private fun ExamStop(
    place: Int,
    words: AnswerWords,
    tell: () -> Unit,
) {
    val look = HifzStrength.WEAK.look()
    RoundCard(Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, color = look.fill) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (place == 0) Res.string.hifz_answer_stop_first else Res.string.hifz_answer_stop),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            TextButton(onClick = tell) { Text(stringResource(Res.string.hifz_answer_tell)) }
        }
        if (place > 0) QuranText(words.before(place), Modifier.fillMaxWidth())
    }
}

private val WaveSize = DpSize(28.dp, 20.dp)
private const val PERCENT = 100
