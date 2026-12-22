package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_stop
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import com.haithamassoli.aywabayan.ui.resources.recite_again
import com.haithamassoli.aywabayan.ui.resources.recite_cancel
import com.haithamassoli.aywabayan.ui.resources.recite_skip
import com.haithamassoli.aywabayan.ui.resources.recite_stop
import com.haithamassoli.aywabayan.ui.resources.recite_stop_short
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * All that is on a phone's screen with the page while a take owns the microphone ([PracticeOverPage]): that it
 * listens, where the reader is, and the way out. A note on a word takes the place of the ayah for a few seconds, so
 * it covers no line and the page keeps no room for it; its underline stays on the page.
 */
@Composable
internal fun RecitationBar(
    state: Recitation,
    modifier: Modifier = Modifier,
) {
    val listening = state.phase == Phase.LISTENING
    val note = rememberLiveNote(state)
    val stopped = state.stopped?.takeIf { listening }
    Row(
        modifier.practiceBar(practiceBarHeight()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MicrophoneTile(listening, TileSize)
        when {
            stopped != null -> LiveNote(stringResource(Res.string.recite_again), stopped.place(), Modifier.weight(1f))
            note != null -> LiveNote(note.label(), note.place(), Modifier.weight(1f))
            else -> LiveStatus(state, Modifier.weight(1f))
        }
        if (stopped != null) SkipButton(state::skip)
        // Once the voice is heard, one tap must not throw the take away: the review «إنهاء» leads to can still
        // discard it. Before that, and while the review is prepared, there is only the way out.
        if (listening) FinishButton(state::stop, compact = stopped != null) else CancelButton(state::close)
    }
}

@Composable
private fun FinishButton(
    stop: () -> Unit,
    compact: Boolean,
) {
    val name = stringResource(Res.string.recite_stop)
    Button(
        onClick = stop,
        shapes = ButtonDefaults.shapes(),
        contentPadding = if (compact) PaddingValues(15.dp) else PaddingValues(start = 14.dp, end = 18.dp),
        modifier = Modifier.heightIn(min = ButtonHeight).semantics { contentDescription = name },
    ) {
        Icon(painterResource(Res.drawable.ic_study_stop), null, Modifier.size(18.dp))
        // Beside «تجاوز» its word would leave none of the row for the place to go back to.
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.recite_stop_short), Modifier.clearAndSetSemantics {}, maxLines = 1)
        }
    }
}

@Composable
private fun CancelButton(close: () -> Unit) {
    FilledTonalButton(
        onClick = close,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.heightIn(min = ButtonHeight),
    ) { Text(stringResource(Res.string.recite_cancel), maxLines = 1) }
}

/** «تجاوز»: the way on for a reader who cannot recall the word the take waits at. */
@Composable
internal fun SkipButton(skip: () -> Unit) {
    FilledTonalButton(
        onClick = skip,
        shapes = ButtonDefaults.shapes(),
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = Modifier.heightIn(min = ButtonHeight),
    ) { Text(stringResource(Res.string.recite_skip), maxLines = 1) }
}

/** An icon and words with the colour, so a note never rests on the colour alone. */
@Composable
private fun LiveNote(
    label: String,
    place: String,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Column(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(painterResource(Res.drawable.ic_warning), null, Modifier.size(16.dp), tint = colors.redText)
            Text(
                label,
                Modifier.weight(1f),
                color = colors.redText,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            place,
            color = colors.secondaryText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val TileSize = 44.dp
private val ButtonHeight = 48.dp
