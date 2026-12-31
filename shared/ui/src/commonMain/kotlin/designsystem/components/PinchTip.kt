package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.text_tip_body
import com.haithamassoli.aywabayan.ui.resources.text_tip_close
import com.haithamassoli.aywabayan.ui.resources.text_tip_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.sqrt

/**
 * The tip that teaches the pinch, once, under the top bar of a page whose text it sizes: two fingertips that part
 * and meet on a tonal circle, «تلميح» and the sentence, and a close button. It arrives a moment after the page, so
 * the reader first sees where they are, settling down from the bar; it leaves upwards when closed or once the
 * reader has pinched. Screen readers hear it as it arrives. The fingertips show the pinch a few times and then rest, as
 * they do from the start under reduced motion; they move again when the tip arrives again.
 *
 * @param visible whether the reader still has to see it; it shows after [ARRIVAL_DELAY_MS] the first time.
 */
@Composable
internal fun PinchTip(
    visible: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ArrivingTip(visible, stringResource(Res.string.text_tip_body), onClose, modifier) { tint ->
        PinchFingers(tint, Modifier.size(30.dp))
    }
}

/**
 * A tip like [PinchTip] for a gesture that does not move: the same card, arrival, departure, close button and polite
 * announcement, with a still [icon] on the tonal circle and its own [body].
 */
@Composable
internal fun GestureTip(
    visible: Boolean,
    body: String,
    icon: Painter,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ArrivingTip(visible, body, onClose, modifier) { tint ->
        Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = tint)
    }
}

/**
 * Keeps a tip [top] below the edge, as a padding would. The tips move with the reader's bars, and are composed whether
 * they show or not: [top] is read as a tip is laid out, so the frames of that move compose nothing, and lay nothing out
 * for a tip closed long ago.
 */
internal fun Modifier.roomAbove(top: () -> Dp): Modifier =
    layout { measurable, constraints ->
        val room = top().roundToPx()
        val tip = measurable.measure(constraints.offset(vertical = -room))
        layout(tip.width, constraints.constrainHeight(tip.height + room)) { tip.place(0, room) }
    }

@Composable
private fun ArrivingTip(
    visible: Boolean,
    body: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (tint: Color) -> Unit,
) {
    val shown = remember { MutableTransitionState(false) }
    LaunchedEffect(visible) {
        if (visible && !shown.currentState) delay(ARRIVAL_DELAY_MS)
        shown.targetState = visible
    }
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visibleState = shown,
        modifier = modifier,
        enter =
            fadeIn(motion.defaultEffectsSpec()) +
                slideInVertically(motion.defaultSpatialSpec()) { -it / SLIDE_FRACTION } +
                scaleIn(motion.defaultSpatialSpec(), initialScale = 0.94f),
        exit =
            fadeOut(motion.fastEffectsSpec()) +
                slideOutVertically(motion.fastSpatialSpec()) { -it / SLIDE_FRACTION } +
                scaleOut(motion.fastSpatialSpec(), targetScale = 0.96f),
    ) {
        TipCard(body, onClose, icon)
    }
}

@Composable
private fun TipCard(
    body: String,
    onClose: () -> Unit,
    icon: @Composable (tint: Color) -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.surfaceContainerHigh,
        contentColor = colors.text,
        shadowElevation = 6.dp,
        border = colors.edgeStroke,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(shape = CircleShape, color = scheme.primaryContainer, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { icon(scheme.onPrimaryContainer) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(Res.string.text_tip_title),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = colors.text,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            }
            IconButton(
                onClick = onClose,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.iconButtonColors(contentColor = colors.secondaryText),
            ) {
                Icon(
                    painterResource(Res.drawable.ic_study_close),
                    stringResource(Res.string.text_tip_close),
                    Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Two fingertips on a diagonal, parting and meeting as in a pinch, each trailing a short line back towards the
 * other. Drawn, not an image: it moves in the layer's draw pass alone, with nothing to lay out.
 */
@Composable
private fun PinchFingers(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val still = rememberReducedMotion()
    val spread = remember { Animatable(if (still) REST else 0f) }
    LaunchedEffect(still) { if (still) spread.snapTo(REST) else spread.pinch() }
    Canvas(modifier) {
        // Eased in and out, so the fingers linger apart and together as a hand does.
        val t = spread.value.let { it * it * (3 - 2 * it) }
        drawFingers(color, t)
    }
}

/**
 * Parts the fingers [PINCHES] times, from together, and lets them rest. Not for as long as the tip is there: a reader may
 * read on under it, and on iOS each of these frames draws the whole window again.
 */
internal suspend fun Animatable<Float, AnimationVector1D>.pinch() {
    snapTo(0f)
    // Each time they part and meet again, but for the last: from there they go to their rest.
    animateTo(1f, repeatable(PINCHES * 2 - 1, tween(PINCH_MS), RepeatMode.Reverse))
    animateTo(REST, tween(PINCH_MS))
}

private fun DrawScope.drawFingers(
    color: Color,
    t: Float,
) {
    val unit = size.minDimension / 2
    val distance = unit * (0.22f + 0.58f * t)
    val diagonal = Offset(1f, -1f) / sqrt(2f)
    val centre = center
    val tip = 3.2.dp.toPx()
    val trail = unit * 0.32f
    for (sign in intArrayOf(1, -1)) {
        val at = centre + diagonal * (distance * sign)
        drawLine(
            color = color.copy(alpha = 0.35f),
            start = at - diagonal * (trail * sign),
            end = at,
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(color, radius = tip, center = at)
    }
}

// Long enough to read the bar first, short enough that the tip still belongs to entering the mode.
private const val ARRIVAL_DELAY_MS = 700L

private const val PINCH_MS = 1100

// Enough to see what they do after reading the sentence beside them.
private const val PINCHES = 3

// A little over halfway open: the still picture still reads as two fingers.
private const val REST = 0.57f

// The card slides in from a third of its height above where it rests, and back up as it goes.
private const val SLIDE_FRACTION = 3
