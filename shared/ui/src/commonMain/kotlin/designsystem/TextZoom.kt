package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.text_zoom_in
import com.haithamassoli.aywabayan.ui.resources.text_zoom_out
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.ln

/**
 * The size of text the reader sets with two fingers, as a multiplier of the text's own sizes.
 *
 * Laying out the visible paragraphs of Arabic text again on every frame of a pinch would drop frames on a long
 * tafsir, so the text is laid out in [TextZoomSteps] only: [scale] changes a few times during a pinch, each change
 * one layout of what is on screen. Between two steps the layout is only drawn larger or smaller ([preview], a
 * graphics layer around the fingers, [pivot]), which costs no layout at all; at most half a step, so the text never
 * runs far past the edges. When the fingers lift, the drawing springs back to the last step.
 *
 * A list keeps the line under the fingers in place as the text grows ([keepUnderPinch]), so the reader does not lose
 * the ayah they are looking at.
 *
 * @param onCommit saves a new size: once per pinch, when the fingers lift, or once per step of [stepBy].
 */
@Stable
internal class TextZoom(
    scale: Float,
    private val onCommit: (Float) -> Unit,
) {
    /** The size the text is laid out in: one of [TextZoomSteps]. */
    var scale by mutableFloatStateOf(nearestStep(scale))
        private set

    /** How much larger the text is drawn than laid out, while the fingers are down; 1 otherwise. */
    var preview by mutableFloatStateOf(1f)
        private set

    /** Where the fingers are, in the pinched layout's coordinates: the point the preview grows from. */
    var pivot by mutableStateOf(Offset.Unspecified)
        private set

    /** Called before each step of a pinch with the pivot's y and the step's ratio, by the list on screen. */
    internal var beforeStep: ((pivotY: Float, ratio: Float) -> Unit)? = null

    // The size the fingers ask for, between the steps; kept within half a step past the smallest and largest.
    private var target = 1f

    // Fingers are down in a pinch: the size is the gesture's until they lift.
    private var gesture = false

    // The spring back after a pinch, while it runs.
    private var settling: Job? = null

    // A size set elsewhere while a pinch had the text, applied once the pinch is over.
    private var pending: Float? = null

    val canGrow: Boolean get() = scale < TextZoomSteps.last()

    val canShrink: Boolean get() = scale > TextZoomSteps.first()

    /**
     * Takes a size set elsewhere (the display sheet, another screen). While a pinch has the text, the latest one
     * waits for the pinch to end, unless the pinch saves a size of its own.
     */
    fun sync(stored: Float) {
        if (gesture || settling?.isActive == true) {
            pending = stored
        } else {
            pending = null
            scale = nearestStep(stored)
        }
    }

    /** One step larger ([steps] 1) or smaller (-1), from a button or an accessibility action. */
    fun stepBy(steps: Int): Boolean {
        val index = (TextZoomSteps.indexOf(scale) + steps).coerceIn(0, TextZoomSteps.lastIndex)
        val next = TextZoomSteps[index]
        if (next == scale) return false
        scale = next
        onCommit(next)
        return true
    }

    internal fun begin(at: Offset) {
        gesture = true
        settling?.cancel()
        settling = null
        target = scale * preview
        pivot = at
    }

    /** Applies [zoom] around [at]; true when the text moved to another step, for a haptic tick. */
    internal fun pinch(
        zoom: Float,
        at: Offset,
    ): Boolean {
        pivot = at
        target = (target * zoom).coerceIn(TextZoomSteps.first() / HALF_STEP, TextZoomSteps.last() * HALF_STEP)
        val step = steppedFrom(scale, target)
        val moved = step != scale
        if (moved) {
            beforeStep?.invoke(at.y, step / scale)
            scale = step
        }
        preview = target / step
        return moved
    }

    /** The fingers lifted: the step the text reached is saved, once, if the pinch changed it. */
    internal fun end(started: Float) {
        gesture = false
        if (scale != started) {
            // The pinch's size is the latest: one set elsewhere meanwhile is older.
            pending = null
            onCommit(scale)
        }
    }

    /** After [end]: the drawing springs back to the layout. However it stops, the preview is gone afterwards. */
    internal suspend fun springBack() {
        try {
            animate(preview, 1f, animationSpec = spring(stiffness = SETTLE_STIFFNESS)) { value, _ -> preview = value }
        } finally {
            // A new pinch that cancelled the spring carries on from the preview as it is.
            if (!gesture) rest()
        }
    }

    /** The gesture was cancelled with the fingers down (the text left the screen): it ends without a spring. */
    internal fun interrupt(started: Float) {
        end(started)
        rest()
    }

    internal fun settleIn(job: Job) {
        settling = job
    }

    private fun rest() {
        preview = 1f
        pending?.let { scale = nearestStep(it) }
        pending = null
    }
}

/**
 * The sizes text is laid out in, from 80 % to 250 %: about a ninth apart, close enough that a pinch feels
 * continuous, far enough apart that one pinch lays the page out only a few times.
 */
internal val TextZoomSteps = listOf(0.8f, 0.9f, 1f, 1.1f, 1.25f, 1.4f, 1.6f, 1.8f, 2f, 2.25f, 2.5f)

/** The step nearest [scale], the way the ear hears sizes: by their ratio. */
internal fun nearestStep(
    scale: Float,
    steps: List<Float> = TextZoomSteps,
): Float = steps.minBy { abs(ln(scale / it)) }

/**
 * The step for [target] while the text is laid out in [current]: the nearest one, but only once [target] is clearly
 * nearer to it, so that fingers resting on the line between two steps do not lay the text out again and again.
 */
internal fun steppedFrom(
    current: Float,
    target: Float,
    steps: List<Float> = TextZoomSteps,
): Float {
    val nearest = nearestStep(target, steps)
    if (nearest == current) return current
    return if (abs(ln(target / nearest)) + HYSTERESIS < abs(ln(target / current))) nearest else current
}

/**
 * Sizes the text of [zoom] with two fingers, and draws the preview between two steps. One finger is left alone
 * (pages turn, lists scroll, ayahs are long-pressed); once two are down the gesture is the pinch's until the last
 * lifts, so a finger lifted first does not turn the page. A pinch does not start over a page being turned
 * ([canStart] false), which would leave the pager between two pages.
 *
 * @param onStep each step the text moves to, for a haptic tick.
 * @param onPinched once a pinch ends, so a hint about the gesture can go.
 */
internal fun Modifier.pinchToZoomText(
    zoom: TextZoom,
    canStart: () -> Boolean,
    onStep: () -> Unit,
    onPinched: () -> Unit,
): Modifier {
    var started = zoom.scale
    return pinchGesture(
        key = zoom,
        canStart = canStart,
        onBegin = { at ->
            started = zoom.scale
            zoom.begin(at)
        },
        onPinch = { by, at -> if (zoom.pinch(by, at)) onStep() },
        onEnd = { scope ->
            zoom.end(started)
            zoom.settleIn(scope.launch { zoom.springBack() })
            onPinched()
        },
        onCancel = { zoom.interrupt(started) },
    )
}

/**
 * Two fingers that spread or pinch: [onBegin] once they are recognised as a pinch ([canStart] permitting), [onPinch]
 * with each change of their span after it, and [onEnd] when the last finger lifts, or [onCancel] if the gesture is
 * cancelled with the fingers down. One finger is left alone; two fingers are never passed on, so the pager, a list
 * or a long press under them never sees them, even before they are recognised.
 */
internal fun Modifier.pinchGesture(
    key: Any,
    canStart: () -> Boolean,
    onBegin: (at: Offset) -> Unit,
    onPinch: (zoom: Float, at: Offset) -> Unit,
    onEnd: (CoroutineScope) -> Unit,
    onCancel: () -> Unit,
): Modifier =
    pointerInput(key) {
        coroutineScope {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var pinching = false
                val recogniser = PinchRecogniser(viewConfiguration.touchSlop)
                try {
                    do {
                        // The initial pass sees the fingers before the pager, the list and the ayahs do.
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2) {
                            if (!pinching) {
                                val recognised = recogniser.zoomOrNull(event)
                                if (recognised != null && canStart()) {
                                    pinching = true
                                    val at = event.calculateCentroid()
                                    onBegin(at)
                                    // The span the fingers covered while the pinch was recognised counts too.
                                    onPinch(recognised, at)
                                }
                            } else {
                                onPinch(event.calculateZoom(), event.calculateCentroid())
                            }
                        }
                        // Two fingers on the text are a pinch, never a scroll, a page turn or a long press.
                        if (pinching || fingers >= 2) event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                } catch (cancelled: CancellationException) {
                    if (pinching) onCancel()
                    throw cancelled
                }
                if (pinching) onEnd(this@coroutineScope)
            }
        }
    }

/** Tells a pinch from two fingers resting on the text: their span has to change by more than [slop]. */
private class PinchRecogniser(
    private val slop: Float,
) {
    // 0 until two fingers have moved: a finger just put down does not count yet.
    private var startSpan = 0f

    /** The zoom the fingers covered since they both moved, once it is a pinch; `null` until then. */
    fun zoomOrNull(event: PointerEvent): Float? {
        val span = event.calculateCentroidSize()
        if (startSpan == 0f) startSpan = span
        return if (startSpan > 0f && abs(span - startSpan) > slop) span / startSpan else null
    }
}

/**
 * Draws [zoom]'s preview: the text larger or smaller around the fingers, between two steps. Read in the layer only,
 * so a frame of the pinch draws again without composing or laying out anything. Clipped, so the larger text stays
 * under the bars rather than over them.
 */
internal fun Modifier.textZoomPreview(zoom: TextZoom): Modifier =
    graphicsLayer {
        val scale = zoom.preview
        scaleX = scale
        scaleY = scale
        val pivot = zoom.pivot
        if (pivot != Offset.Unspecified && size.width > 0f && size.height > 0f) {
            transformOrigin = TransformOrigin(pivot.x / size.width, pivot.y / size.height)
        }
        clip = scale != 1f
        compositingStrategy = if (scale != 1f) TextZoomPreviewCompositing else CompositingStrategy.Auto
    }

/** How the preview's layer is drawn while it is scaled: as cheaply as each platform's renderer allows. */
internal expect val TextZoomPreviewCompositing: CompositingStrategy

/**
 * Keeps the line under the fingers in place while a pinch lays the text of [listState] out larger or smaller: before
 * each step the list notes the item under them ([anchorUnder]), and the next layout, the step's, puts it back
 * ([settleAnchor]). Only that layout: an anchor that it did not bring on screen is dropped, rather than snapping the
 * list when the reader scrolls back to it later. Layouts are observed only while an anchor waits.
 */
@Composable
internal fun KeepUnderPinch(
    listState: LazyListState,
    zoom: TextZoom,
) {
    // The anchor of the last step, and the layout it was taken in.
    var pending by remember(listState) { mutableStateOf<Pair<ListAnchor, LazyListLayoutInfo>?>(null) }
    DisposableEffect(zoom, listState) {
        val hook: (Float, Float) -> Unit = { y, ratio ->
            val before = listState.layoutInfo
            pending = listState.anchorUnder(y, ratio)?.let { it to before }
        }
        zoom.beforeStep = hook
        onDispose {
            if (zoom.beforeStep === hook) zoom.beforeStep = null
            pending = null
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { pending?.let { (anchor, before) -> anchor.takeIf { listState.layoutInfo !== before } } }
            .filterNotNull()
            .collect { anchor ->
                pending = null
                listState.settleAnchor(anchor)
            }
    }
}

/**
 * The line height of the text around at [scale], for text sized by a pinch: font sizes alone would grow into the
 * lines above and below them.
 */
@Composable
@ReadOnlyComposable
internal fun scaledLineHeight(scale: Float): TextUnit =
    LocalTextStyle.current.lineHeight.let { if (it.isSpecified) it * scale else it }

/** Screen reader actions that size the text a step at a time: what a pinch does, for those who cannot pinch. */
@Composable
internal fun textZoomActions(zoom: TextZoom): List<CustomAccessibilityAction> {
    val larger = stringResource(Res.string.text_zoom_in)
    val smaller = stringResource(Res.string.text_zoom_out)
    return buildList {
        if (zoom.canGrow) add(CustomAccessibilityAction(larger) { zoom.stepBy(1) })
        if (zoom.canShrink) add(CustomAccessibilityAction(smaller) { zoom.stepBy(-1) })
    }
}

/**
 * Where the line under the fingers is in this list, to put it back there once the text has grown by `ratio`: the
 * item under them and how far down that item they are. The item is scrolled to at once, at the place its new size is
 * expected to give it (a paragraph grows in width and in line height, so by the square of the ratio); [settleAnchor]
 * then corrects for the size it really took.
 */
internal fun LazyListState.anchorUnder(
    pivotY: Float,
    ratio: Float,
): ListAnchor? {
    val info = layoutInfo
    // Item offsets count from the end of the content padding; the pivot from the top of the list.
    val y = pivotY + info.viewportStartOffset
    val item = info.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return null
    val fraction = (y - item.offset) / item.size.coerceAtLeast(1)
    val expected = item.size * ratio * ratio
    requestScrollToItem(item.index, (fraction * expected - y).toInt())
    return ListAnchor(item.index, fraction, y)
}

/** The item [index] had [fraction] of its height above [y] (in item offsets) before a step of the text size. */
internal data class ListAnchor(
    val index: Int,
    val fraction: Float,
    val y: Float,
)

/**
 * Puts [anchor] back under the fingers once the list has laid the new size out; false while the item is not laid
 * out yet. The error left by the guess of [anchorUnder] is a few pixels on a short item, more on a long paragraph.
 */
internal fun LazyListState.settleAnchor(anchor: ListAnchor): Boolean {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == anchor.index } ?: return false
    val delta = item.offset + anchor.fraction * item.size - anchor.y
    if (abs(delta) >= 1f) dispatchRawDelta(delta)
    return true
}

// Half a step past the ends: the text gives a little, then springs back.
private const val HALF_STEP = 1.05f

// About a tenth of a step in ratio.
private const val HYSTERESIS = 0.012f

private const val SETTLE_STIFFNESS = 600f
