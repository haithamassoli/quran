package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_gave_up
import com.haithamassoli.aywabayan.ui.resources.hifz_less
import com.haithamassoli.aywabayan.ui.resources.hifz_more
import com.haithamassoli.aywabayan.ui.resources.hifz_next
import com.haithamassoli.aywabayan.ui.resources.hifz_openings
import com.haithamassoli.aywabayan.ui.resources.hifz_prompts
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * An examiner's sheet: how often the reader was stopped, and how often told the words. The one who listens fills it, or
 * the microphone did ([QuestionDone.heard]) and the reader can put it right. Of an answer it heard too little of, it
 * says so instead.
 */
@Composable
internal fun ColumnScope.ExamMarks(
    question: HifzQuestion,
    state: QuestionState,
    done: (HifzAnswer) -> Unit,
) {
    val heard = state.done.heard
    val prompts = state.done.prompts ?: heard?.prompts ?: 0
    val openings = state.done.openings ?: heard?.openings ?: 0

    fun answer(grade: HifzStrength) = done(HifzAnswer(question, grade, prompts, openings, heard?.ayahs.orEmpty()))
    if (heard?.grade == HifzStrength.LOST && !state.done.changing) {
        HeardGrade(HifzStrength.LOST) { state.change { copy(changing = true) } }
        PrimaryButton(stringResource(Res.string.hifz_next), { answer(HifzStrength.LOST) }, large = true)
        return
    }
    RoundCard {
        CounterRow(Res.string.hifz_prompts, prompts) { state.change { copy(prompts = it) } }
        CounterRow(Res.string.hifz_openings, openings) { state.change { copy(openings = it) } }
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(
            stringResource(Res.string.hifz_next),
            {
                val clean = prompts == 0 && openings == 0
                answer(if (clean) HifzStrength.STRONG else HifzStrength.FAIR)
            },
            Modifier.weight(1f).fillMaxHeight(),
        )
        SecondaryButton(
            stringResource(Res.string.hifz_gave_up),
            { answer(HifzStrength.LOST) },
            Modifier.fillMaxHeight(),
        )
    }
}

@Composable
private fun CounterRow(
    label: StringResource,
    value: Int,
    change: (Int) -> Unit,
) {
    val name = stringResource(label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        DockIcon(
            Res.drawable.ic_remove,
            stringResource(Res.string.hifz_less, name),
            { change(value - 1) },
            enabled = value > 0,
        )
        Text(
            value.toArabicIndicDigits(),
            Modifier.widthIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        DockIcon(
            Res.drawable.ic_add,
            stringResource(Res.string.hifz_more, name),
            { change(value + 1) },
            enabled = value < MOST_FAULTS,
        )
    }
}

private const val MOST_FAULTS = 20
