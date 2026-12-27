package com.haithamassoli.aywabayan.ui.listening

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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart

/**
 * The listening screen at rest: a while after the last touch only the ayah and the scene behind it are left, the
 * ayah as large as the screen can hold ([RestingAyah]), and the next touch anywhere brings the header and the controls
 * back. That touch only wakes the screen, so a finger looking for the controls never pauses the recitation by landing
 * on a button it could not see.
 */
@Stable
internal class SceneRest {
    var resting by mutableStateOf(false)
        private set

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
    onFocusChanged { rest.focus(it.hasFocus) }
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
    resting: () -> Boolean,
) {
    val seen by derivedStateOf(seen)

    /** Out of sight until the next touch, which puts everything back in its place before any of it is [seen]. */
    val gone by derivedStateOf { resting() && !seen() }

    /** By a modal sheet, and the scene behind them too: what moves by itself stands still then, and goes on from there. */
    var covered by mutableStateOf(false)
}

@Composable
internal fun rememberVeil(rest: SceneRest): Veil {
    val alpha =
        animateFloatAsState(
            if (rest.resting) 0f else 1f,
            if (rest.resting) tween(LEAVING_MILLIS) else tween(RETURNING_MILLIS, RETURNING_DELAY),
        )
    return remember(alpha, rest) {
        val fading = Modifier.graphicsLayer { this.alpha = alpha.value }
        Veil(fading, seen = { alpha.value > 0f }, resting = { rest.resting })
    }
}

private const val ASK_AGAIN_MILLIS = 1_000L
private const val REST_AFTER_MILLIS = 8_000L
private const val LEAVING_MILLIS = 900
private const val RETURNING_MILLIS = 260

/** The ayah at rest goes first, and the one on the stage is laid out again meanwhile. */
private const val RETURNING_DELAY = 100
