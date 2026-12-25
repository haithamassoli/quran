package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.isMemorizationNote
import com.haithamassoli.aywabayan.ui.designsystem.components.ButtonLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.tonalColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asQuranWord
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.note_dismiss
import com.haithamassoli.aywabayan.ui.resources.note_dismissed
import com.haithamassoli.aywabayan.ui.resources.note_restore
import com.haithamassoli.aywabayan.ui.resources.report_confirm
import com.haithamassoli.aywabayan.ui.resources.report_confirmed
import org.jetbrains.compose.resources.stringResource

/**
 * One note: the word, what the engine noted, its place, the sounds it compared and one line on how to make the right
 * one. Dismissed, it keeps its place with only the word and the way back, so a wrong tap costs nothing.
 *
 * @param shape the notes are joined into one card, round at its ends.
 * @param toggle dismisses the note or brings it back; `null` for a saved result.
 */
@Composable
internal fun NoteCard(
    practice: Memorization,
    note: Warning,
    text: String?,
    shape: Shape,
    dismissed: Boolean = false,
    toggle: (() -> Unit)? = null,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (dismissed) {
            DismissedNote(text) { toggle?.invoke() }
        } else {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Side by side while both fit: some of the names are as long as the row.
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    text?.let { Text(it, style = MaterialTheme.typography.headlineLarge.asQuranWord()) }
                    NoteKind(note)
                }
                NoteBody(note)
                FlowRow(
                    Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ConfirmSpot(practice, note.word.toString())
                    toggle?.let {
                        TextButton(onClick = it, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.note_dismiss))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DismissedNote(
    text: String?,
    restore: () -> Unit,
) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        text?.let {
            Text(it, Modifier.alpha(DISMISSED_ALPHA), style = MaterialTheme.typography.titleLarge.asQuranWord())
        }
        Text(
            stringResource(Res.string.note_dismissed),
            Modifier.weight(1f),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = restore, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(Res.string.note_restore))
        }
    }
}

/** What the engine noted. A word forgotten or changed is red, as its line on the page; how a sound was made is not. */
@Composable
private fun NoteKind(note: Warning) {
    val scheme = MaterialTheme.colorScheme
    val forgotten = isMemorizationNote(note.kind)
    Text(
        note.label(),
        Modifier
            .background(if (forgotten) scheme.errorContainer else scheme.secondaryContainer, CircleShape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        color = if (forgotten) scheme.onErrorContainer else scheme.onSecondaryContainer,
        style = MaterialTheme.typography.labelLargeEmphasized,
    )
}

@Composable
private fun ColumnScope.NoteBody(note: Warning) {
    Text(
        note.place(),
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
    (note.slip?.text() ?: note.madd?.text())?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    tipFor(note.kind, note.slip, note.madd)?.let {
        Text(
            stringResource(it),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ConfirmSpot(
    practice: Memorization,
    key: String,
) {
    val confirmed = key in practice.options.review.confirmed
    FilledTonalButton(
        onClick = { practice.confirmSpot(key) },
        enabled = !confirmed,
        shapes = ButtonDefaults.shapes(),
        colors = tonalColors(),
    ) {
        ButtonLabel(
            if (confirmed) Res.drawable.ic_check else Res.drawable.ic_add,
            stringResource(if (confirmed) Res.string.report_confirmed else Res.string.report_confirm),
        )
    }
}

private const val DISMISSED_ALPHA = 0.5f
