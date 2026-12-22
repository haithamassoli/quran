package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart
import kotlin.math.abs

/**
 * The listening screen at rest: a while after the last touch only the ayah and the scene behind it are left, the
 * ayah in the middle of the screen ([restsInMiddle]), and the next touch anywhere brings the header and the controls
 * back. That touch only wakes the screen, so a finger looking
 * for the controls never pauses the recitation by landing on a button it could not see.
 */
@Stable
internal class SceneRest {
    var resting by mutableStateOf(false)
        private set

    /** The whole screen, whose middle the ayah rests in. */
    var screen: LayoutCoordinates? = null

    private var held = false
    private var focused = false
    private var byKeys = false

    /** Something of the reader happened; only the last one matters. */
    private val signs = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** The reader is here, or something needs the controls: they come back, and the wait starts over. */
    fun wake() {
        resting = false
        signs.tryEmit(Unit)
    }

    /** A pointer moved, or a finger is [held] on the screen: until it lifts, the screen does not rest. */
    fun touch(held: Boolean) {
        this.held = held
        if (held) byKeys = false
        wake()
    }

    fun key() {
        byKeys = true
        wake()
    }

    /** The focus came to a control or left them all. One that no press brought there came with the keyboard. */
    fun focus(focused: Boolean) {
        this.focused = focused
        if (focused && !held) byKeys = true
        wake()
    }

    /**
     * Rests each time the reader has left the screen alone for [patience] milliseconds, until cancelled. Not while a
     * finger is held on it, nor while the keyboard's focus is on a control, which would act out of sight; nor while the
     * controls are [needed]: a screen reader can start at any time, so that is asked after every wait, and again every
     * second of the rest.
     */
    suspend fun watch(
        patience: () -> Long,
        needed: () -> Boolean = { false },
    ) {
        signs.onStart { emit(Unit) }.collectLatest {
            if (!held && !(focused && byKeys)) {
                while (true) {
                    do delay(patience()) while (needed())
                    resting = true
                    while (!needed()) delay(ASK_AGAIN_MILLIS)
                    resting = false
                }
            }
        }
    }
}

/**
 * Rests only while the recitation plays and the screen is [alone]: a pause, the end or an open sheet needs the
 * controls. It rests through the loading between two ayahs too, which would otherwise bring them back every time.
 */
@Composable
internal fun rememberSceneRest(
    state: ListeningState,
    alone: Boolean,
): SceneRest {
    val mayRest = alone && state.ready && state.playing
    val rest = remember { SceneRest() }
    val assistance = rememberAssistance()
    LaunchedEffect(mayRest) {
        if (mayRest) {
            rest.watch({ assistance.patience(REST_AFTER_MILLIS) }, assistance::needsControls)
        } else {
            rest.wake()
        }
    }
    return rest
}

/** What the reader's accessibility settings ask of controls that hide themselves, as they are at each call. */
internal interface Assistance {
    /** [millis], or longer when the reader set a longer time to act in the system. */
    fun patience(millis: Long): Long

    /** Whether a screen reader or switches are in use: they cannot find what is hidden. */
    fun needsControls(): Boolean
}

@Composable
internal expect fun rememberAssistance(): Assistance

/** Any touch, moving pointer, key or focus wakes [rest], and the touch that does is kept from what lies under it. */
internal fun Modifier.wakes(rest: SceneRest): Modifier =
    onPlaced { rest.screen = it }
        .onFocusChanged { rest.focus(it.hasFocus) }
        .onPreviewKeyEvent {
            rest.key()
            false
        }.pointerInput(rest) {
            awaitPointerEventScope {
                var held = false
                var waking = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = event.changes.any { it.pressed }
                    if (pressed && !held) waking = rest.resting
                    if (pressed || held || event.moves()) rest.touch(pressed)
                    if (waking) event.changes.forEach { it.consume() }
                    if (!pressed) waking = false
                    held = pressed
                }
            }
        }

/** Not every event of a hovering mouse is one: it also hears of the layout changing under it while it stays still. */
private fun PointerEvent.moves() = type == PointerEventType.Scroll || changes.any { it.positionChangedIgnoreConsumed() }

/** What fades with [SceneRest]: [modifier] over each piece, and whether anything of it is still [seen]. */
@Stable
internal class Veil(
    val modifier: Modifier,
    seen: () -> Boolean,
) {
    val seen by derivedStateOf(seen)
}

@Composable
internal fun rememberVeil(rest: SceneRest): Veil {
    val alpha =
        animateFloatAsState(
            if (rest.resting) 0f else 1f,
            if (rest.resting) tween(LEAVING_MILLIS) else tween(RETURNING_MILLIS, RETURNING_DELAY),
        )
    return remember(alpha) { Veil(Modifier.graphicsLayer { this.alpha = alpha.value }) { alpha.value > 0f } }
}

/**
 * Takes the ayah's stage to the middle of the screen while [rest] rests, and back to its place between the header and
 * the controls when it wakes. It sets off slowly once the controls have begun to fade, and comes back quickly, setting
 * off before they return, so that it is mostly out of their way. Only the drawing moves: no line of the ayah breaks
 * elsewhere, and a long one stays scrolled where it was. With reduced motion it fades out in one place and in at the
 * other instead.
 *
 * Not where a [folded] screen keeps the ayah to one side: its middle is the fold. A screen folded or unfolded while it
 * rests has the ayah in its new place at once.
 */
@Composable
internal fun Modifier.restsInMiddle(
    rest: SceneRest,
    folded: Boolean,
): Modifier {
    val still = rememberReducedMotion()
    val progress =
        animateFloatAsState(
            if (rest.resting) 1f else 0f,
            if (rest.resting) {
                tween(CENTRING_MILLIS, CENTRING_DELAY, EaseInOutCubic)
            } else {
                tween(COMING_BACK_MILLIS, easing = ComingBack)
            },
        )
    var way by remember { mutableStateOf(Offset.Zero) }
    // Measured outside the layer that moves, so the way stays the same while the stage is on it.
    return onGloballyPositioned { stage ->
        rest.screen?.takeIf { it.isAttached }?.let {
            way = it.size.center.toOffset() - it.localPositionOf(stage, stage.size.center.toOffset())
        }
    }.graphicsLayer {
        // Here and not in the progress: folding or unfolding a screen at rest is no reason to set off again.
        if (folded) return@graphicsLayer
        val done = progress.value
        val moved = if (still) (if (done < HALFWAY) 0f else 1f) else done
        translationX = way.x * moved
        translationY = way.y * moved
        if (still) alpha = abs(done - HALFWAY) / HALFWAY
    }
}

private const val ASK_AGAIN_MILLIS = 1_000L
private const val REST_AFTER_MILLIS = 8_000L
private const val LEAVING_MILLIS = 900
private const val RETURNING_MILLIS = 260
private const val RETURNING_DELAY = 100
private const val CENTRING_MILLIS = 1_300
private const val CENTRING_DELAY = 300
private const val COMING_BACK_MILLIS = 480
private const val HALFWAY = 0.5f

/** Most of the way at once, under the finger, then a soft arrival. */
private val ComingBack = CubicBezierEasing(0.2f, 0.7f, 0.3f, 1f)
