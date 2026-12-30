package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.SurahPalette
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.ic_unfold_more
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_controls
import com.haithamassoli.aywabayan.ui.resources.listening_excerpt_progress
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_progress
import com.haithamassoli.aywabayan.ui.resources.listening_return
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What is left of the controls while the reader looks through the ayahs: play, and where the voice is. The rest of it
 * is the way back to the recited ayah, and to the controls with it.
 */
@Composable
internal fun ListeningBrowseBar(
    state: ListeningState,
    list: LazyListState,
    away: Boolean,
    toggle: () -> Unit,
    comeBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = animatedPalette(state.key.surah)
    val action = stringResource(if (away) Res.string.listening_return else Res.string.listening_controls)
    Surface(
        modifier.padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = GroupWidth).fillMaxWidth(),
        shape = CircleShape,
        color = DeepInk.copy(alpha = BAR),
        contentColor = Pearl,
        border = BorderStroke(1.dp, Pearl.copy(alpha = BAR_EDGE)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Play(state, palette, toggle)
            Row(
                Modifier
                    .weight(1f)
                    .clickable(onClickLabel = action, role = Role.Button, onClick = comeBack)
                    .heightIn(min = 64.dp)
                    .padding(start = 8.dp, end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        progress(state),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            state.failed -> stringResource(Res.string.study_audio_failed)
                            away -> action
                            else -> state.voice
                        },
                        color = if (away || state.failed) palette.accent else Pearl.copy(alpha = SECONDARY),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (away) {
                    VoiceArrow(state, list)
                } else {
                    Icon(painterResource(Res.drawable.ic_unfold_more), null)
                }
            }
        }
    }
}

@Composable
private fun Play(
    state: ListeningState,
    palette: SurahPalette,
    toggle: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    FilledIconButton(
        onClick = {
            haptics.playbackToggled(state)
            toggle()
        },
        modifier = Modifier.padding(6.dp).size(52.dp),
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledIconButtonColors(palette.accent, palette.base),
    ) {
        Icon(
            painterResource(if (state.playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
            stringResource(
                when {
                    state.playing -> Res.string.listen_pause
                    state.failed -> Res.string.pack_retry
                    else -> Res.string.listening_play
                },
            ),
            Modifier.size(28.dp),
        )
    }
}

@Composable
private fun progress(state: ListeningState): String {
    val excerpt = state.excerpt?.excerpt
    return stringResource(
        if (excerpt == null) Res.string.listening_progress else Res.string.listening_excerpt_progress,
        state.key.ayah.toArabicIndicDigits(),
        (excerpt?.ayahs?.last ?: state.places).toArabicIndicDigits(),
    )
}

/** Darker than the buttons, as the reciter's card: the scene is at its brightest down here. */
private const val BAR = 0.55f
private const val BAR_EDGE = 0.18f
private const val SECONDARY = 0.88f
