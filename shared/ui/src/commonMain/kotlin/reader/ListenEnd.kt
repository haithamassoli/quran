package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_few
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_many
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_one
import com.haithamassoli.aywabayan.ui.resources.hifz_ayahs_other
import com.haithamassoli.aywabayan.ui.resources.hifz_times_few
import com.haithamassoli.aywabayan.ui.resources.hifz_times_many
import com.haithamassoli.aywabayan.ui.resources.hifz_times_one
import com.haithamassoli.aywabayan.ui.resources.listen_again
import com.haithamassoli.aywabayan.ui.resources.listen_edit
import com.haithamassoli.aywabayan.ui.resources.listen_finish
import com.haithamassoli.aywabayan.ui.resources.listen_heard
import com.haithamassoli.aywabayan.ui.resources.listen_heard_rounds
import com.haithamassoli.aywabayan.ui.resources.listen_heard_two
import com.haithamassoli.aywabayan.ui.resources.listen_next_step
import com.haithamassoli.aywabayan.ui.resources.listen_recite
import com.haithamassoli.aywabayan.ui.resources.listen_times_two
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What was heard, and what comes next: to recite it from memory, to hear it again or to change it. */
@Composable
internal fun ListenEnd(
    listen: ListenPractice,
    session: ListenSession,
    recite: (Passage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(Res.string.listen_finish),
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
                color = colors.text,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            // Not after ayahs the reader went past: they were not heard that often.
            if (!session.skipped) EndText(heardText(session.options))
            EndText(stringResource(Res.string.listen_next_step))
        }
        Button(
            onClick = { recite(session.options.passage) },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(stringResource(Res.string.listen_recite), style = MaterialTheme.typography.titleSmallEmphasized)
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EndButton(Res.string.listen_again, listen::start)
            EndButton(Res.string.listen_edit, listen::change)
        }
    }
}

@Composable
private fun EndText(text: String) =
    Text(text, color = AyWaBayanThemeTokens.colors.secondaryText, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun RowScope.EndButton(
    label: StringResource,
    click: () -> Unit,
) {
    FilledTonalButton(
        onClick = click,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
    ) { Text(stringResource(label), textAlign = TextAlign.Center) }
}

/** «سمعت ٣ آيات، كل آية مرتين.» */
@Composable
private fun heardText(options: ListenOptions): String {
    val ayahs = counted(options.passage.to - options.passage.from + 1, HeardAyahForms)
    val each = counted(options.each, HeardTimesForms)
    return if (options.rounds > 1) {
        stringResource(Res.string.listen_heard_rounds, ayahs, each, counted(options.rounds, HeardTimesForms))
    } else {
        stringResource(Res.string.listen_heard, ayahs, each)
    }
}

private val HeardAyahForms =
    CountForms(
        Res.string.hifz_ayahs_one,
        Res.string.listen_heard_two,
        Res.string.hifz_ayahs_few,
        Res.string.hifz_ayahs_many,
        Res.string.hifz_ayahs_other,
    )

private val HeardTimesForms =
    CountForms(
        Res.string.hifz_times_one,
        Res.string.listen_times_two,
        Res.string.hifz_times_few,
        Res.string.hifz_times_many,
    )
