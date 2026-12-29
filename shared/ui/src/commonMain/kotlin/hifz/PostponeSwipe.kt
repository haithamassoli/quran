package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.CardShape
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_postpone
import com.haithamassoli.aywabayan.ui.resources.ic_history
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A question that can be swiped away to the end of the test, to the right as the pages of the mushaf are turned. Nothing
 * moves without [postpone]. The button at the foot does the same, for who does not know the swipe or cannot make it.
 */
@Composable
internal fun PostponeSwipe(
    postpone: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentPostpone by rememberUpdatedState(postpone)
    val haptics = LocalHapticFeedback.current
    // Not an Animatable: moved from its own coroutine, the last step of the finger would stop what letting go began.
    var offset by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<Job?>(null) }
    var width by remember { mutableIntStateOf(0) }
    val moved by remember { derivedStateOf { offset > 0f } }
    val far by remember { derivedStateOf { width > 0 && offset >= width * FAR_ENOUGH } }
    if (far) LaunchedEffect(Unit) { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    Box(
        Modifier.onSizeChanged { width = it.width }.draggable(
            rememberDraggableState { delta -> offset = (offset + delta).coerceIn(0f, width.toFloat()) },
            Orientation.Horizontal,
            enabled = postpone != null,
            onDragStarted = { settling?.cancel() },
            onDragStopped = {
                val away = far
                settling =
                    scope.launch {
                        if (away) {
                            animate(offset, width.toFloat(), animationSpec = spec) { value, _ -> offset = value }
                            currentPostpone?.invoke()
                        }
                        animate(offset, 0f, animationSpec = spec) { value, _ -> offset = value }
                    }
            },
        ),
    ) {
        if (moved) Behind()
        Column(
            Modifier.graphicsLayer { translationX = offset },
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** What letting go will do, on the ground the card leaves. */
@Composable
private fun BoxScope.Behind() {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.matchParentSize().background(scheme.tertiaryContainer, CardShape).clearAndSetSemantics {},
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            Modifier.padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(Res.drawable.ic_history), null, Modifier.size(26.dp), scheme.onTertiaryContainer)
            Text(
                stringResource(Res.string.hifz_postpone),
                color = scheme.onTertiaryContainer,
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** Of the width of the card: farther than a finger strays while it scrolls. */
private const val FAR_ENOUGH = 0.35f
