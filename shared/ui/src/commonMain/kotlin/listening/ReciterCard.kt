package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.ic_voice
import com.haithamassoli.aywabayan.ui.resources.listening_reciter
import com.haithamassoli.aywabayan.ui.resources.listening_reciter_card
import com.haithamassoli.aywabayan.ui.resources.listening_speed_card
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Who recites and how fast, as the two halves of one card: each opens its own choices, and their corners are small
 * where they meet.
 */
@Composable
internal fun ReciterCard(
    state: ListeningState,
    open: (ListeningSheet) -> Unit,
) {
    val edge = BorderStroke(1.dp, Pearl.copy(alpha = CARD_EDGE))
    Row(
        Modifier
            .widthIn(max = GroupWidth)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(CardSplit),
    ) {
        VoiceButton(state, edge, Modifier.weight(1f).fillMaxHeight()) { open(ListeningSheet.VOICE) }
        val golden = state.speed != NORMAL_SPEED
        val speed = speedLabel(state.speed)
        val description = stringResource(Res.string.listening_speed_card, speed)
        Button(
            onClick = { open(ListeningSheet.SPEED) },
            shapes = ButtonShapes(SpeedShape, PressedCard),
            modifier =
                Modifier
                    .widthIn(min = 72.dp)
                    .heightIn(min = CardHeight)
                    .fillMaxHeight()
                    .semantics { contentDescription = description },
            // Golden when it is not the recorded pace.
            colors =
                if (golden) {
                    ButtonDefaults.buttonColors(Gold, DeepInk)
                } else {
                    ButtonDefaults.buttonColors(DeepInk.copy(alpha = CARD), Pearl)
                },
            border = edge,
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
            Text(
                speed,
                Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VoiceButton(
    state: ListeningState,
    edge: BorderStroke,
    modifier: Modifier = Modifier,
    choose: () -> Unit,
) {
    val excerpt = state.excerpt?.excerpt
    val description = stringResource(Res.string.listening_reciter_card, state.voice)
    Button(
        onClick = choose,
        shapes = ButtonShapes(VoiceShape, PressedCard),
        modifier = modifier.heightIn(min = CardHeight).semantics { contentDescription = description },
        colors = ButtonDefaults.buttonColors(DeepInk.copy(alpha = CARD), Pearl),
        border = edge,
        contentPadding = PaddingValues(start = 6.dp, top = 6.dp, end = 14.dp, bottom = 6.dp),
    ) {
        // The button says all of it in one sentence; its pieces would be read one by one otherwise.
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(48.dp).background(Gold, RoundedCornerShape(24.dp, 16.dp, 16.dp, 24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(Res.drawable.ic_voice), null, Modifier.size(24.dp), tint = DeepInk)
            }
            Column(Modifier.weight(1f)) {
                // The tag shares the line of the label: beside the name it would cut a long one short.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.listening_reciter),
                        color = Pearl.copy(alpha = SECONDARY),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    (if (excerpt == null) state.reciter.recording else excerpt.recording)?.let { RecordingTag(it) }
                }
                Text(
                    excerpt?.person ?: state.reciter.person,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.size(20.dp).rotate(DOWN))
        }
    }
}

/** The card is a darker pane than the buttons: it can sit on the sun and the bright horizon. */
private const val CARD = 0.55f
private const val CARD_EDGE = 0.18f
private const val SECONDARY = 0.88f
private const val DOWN = 90f
private val CardHeight = 60.dp

/** Between the halves of the reciter card, whose outer ends are as round as a button's. */
private val CardSplit = 4.dp
private val VoiceShape = RoundedCornerShape(topStart = 30.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 30.dp)
private val SpeedShape = RoundedCornerShape(topStart = 12.dp, topEnd = 30.dp, bottomEnd = 30.dp, bottomStart = 12.dp)
private val PressedCard = RoundedCornerShape(18.dp)
