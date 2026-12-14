package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.animation.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// The quiet motion of the app: things fade to where they are going, and travel a few dp at most. Nothing that
// leaves stays behind to be tapped or read by a screen reader, so only what arrives is animated here.

/** Fades content in when it enters the screen, rising by [rise] into its place. */
@Composable
internal fun Modifier.fadesIn(rise: Dp = 0.dp): Modifier = arriving(key = Unit, atOnce = false, rise = rise)

/**
 * Fades content in again each time [key] changes, such as the list under a tab. What is there first shows at once:
 * the entrance of the screen or the sheet around it is motion enough.
 */
@Composable
internal fun Modifier.fadesInOn(
    key: Any?,
    rise: Dp = 0.dp,
): Modifier {
    val first = remember { FirstKey(key) }
    SideEffect { if (first.key != key) first.passed = true }
    return arriving(key, atOnce = !first.passed && first.key == key, rise = rise)
}

private class FirstKey(
    val key: Any?,
) {
    var passed = false
}

@Composable
private fun Modifier.arriving(
    key: Any?,
    atOnce: Boolean,
    rise: Dp,
): Modifier {
    val progress = remember(key) { Animatable(if (atOnce) 1f else 0f) }
    var arrived by remember(key) { mutableStateOf(atOnce) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(progress) {
        progress.animateTo(1f, spec)
        arrived = true
    }
    // The layer goes once it has nothing left to do, so a page or a long list is not drawn through it for good.
    if (arrived) return this
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * rise.toPx()
    }
}

/** Opens the room [content] needs while it fades in, and closes it again once it is no longer [visible]. */
@Composable
internal fun Unfolding(
    visible: Boolean,
    spacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    // Effects specs for the size too: the spatial ones overshoot, and the rows below would bounce with it.
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(motion.defaultEffectsSpec()) + fadeIn(motion.slowEffectsSpec()),
        exit = shrinkVertically(motion.defaultEffectsSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/**
 * The colours of some highlights, read while drawing: a new one fades in, a changed one blends into its next colour
 * and a removed one fades out.
 */
internal class FadingColors<K>(
    initial: Map<K, Color> = emptyMap(),
) {
    private val shown = mutableStateMapOf<K, Animatable<Color, AnimationVector4D>>()

    init {
        initial.forEach { (key, color) -> shown[key] = Animatable(color) }
    }

    operator fun get(key: K): Color? = shown[key]?.value

    /** Moves from whatever shows now to [targets], so a change can interrupt the one before it at any point. */
    suspend fun settle(
        targets: Map<K, Color>,
        spec: FiniteAnimationSpec<Color>,
    ) = coroutineScope {
        for ((key, color) in targets) {
            val fade = shown.getOrPut(key) { Animatable(color.copy(alpha = 0f)) }
            if (fade.value != color) launch { fade.animateTo(color, spec) }
        }
        for (key in shown.keys - targets.keys) {
            val fade = shown.getValue(key)
            launch {
                fade.animateTo(fade.value.copy(alpha = 0f), spec)
                shown.remove(key)
            }
        }
    }
}

/**
 * [FadingColors] that follow [targets], which may read snapshot state. A new [owner] (another page) starts with its
 * colours in place: only what changes under the reader's eyes fades.
 *
 * @param empty start without colours instead, so that all of them fade in.
 */
@Composable
internal fun <K> rememberFadingColors(
    owner: Any?,
    empty: Boolean = false,
    targets: () -> Map<K, Color>,
): FadingColors<K> {
    val latest by rememberUpdatedState(targets)
    val colors =
        remember(owner) {
            FadingColors(if (empty) emptyMap() else Snapshot.withoutReadObservation(targets))
        }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Color>()
    LaunchedEffect(colors) { snapshotFlow { latest() }.collectLatest { colors.settle(it, spec) } }
    return colors
}
