package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.settings.ReadingTextSettings
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.TextZoomPreviewCompositing
import com.haithamassoli.aywabayan.ui.designsystem.TextZoomSteps
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.nearestStep
import com.haithamassoli.aywabayan.ui.designsystem.pinchGesture
import com.haithamassoli.aywabayan.ui.designsystem.steppedFrom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The zoom of the reading and tajweed modes: two fingers spread on the printed page turn it into its ayahs as one
 * continuous text ([ReflowPageView]) that wraps to the width of the screen, larger at each step; pinched back below
 * the smallest step, the printed page returns.
 *
 * The printed page is an image of fixed lines, so it cannot grow by steps: while the fingers spread on it, it is only
 * drawn larger around them ([preview]), and once they ask for more than [ENTER_ZOOM] the page gives way to its text
 * at the size the reader left it at last ([remembered]). From there a pinch steps the text as [TextZoom] does, the
 * size it asks for counted again from that size, so a spread that goes on keeps growing the text. Below [EXIT_ZOOM]
 * the page returns, and spreading again in the same gesture brings the text back: the two thresholds are apart, so
 * fingers that rest between them do not switch back and forth.
 *
 * The zoom is not restored at launch: the reader always opens on the printed page. Only [remembered] is kept.
 *
 * @param onCommit saves a new text size: once per pinch, when the fingers lift, or once per step of [stepBy].
 */
@Stable
internal class ReadingZoom(
    remembered: Float? = null,
    private val onCommit: (Float) -> Unit = {},
) {
    /** The size the text is laid out in, one of [ReflowSteps]; `null` while the printed page shows. */
    var scale by mutableStateOf<Float?>(null)
        private set

    val zoomed: Boolean get() = scale != null

    /** What Back does: while the text shows, it gives the printed page back. */
    val back: (() -> Unit)? get() = if (zoomed) ::exit else null

    /** How much larger the page or the text is drawn than laid out, while the fingers are down; 1 otherwise. */
    var preview by mutableFloatStateOf(1f)
        private set

    /** Where the fingers are, in the pinched layout's coordinates: the point the preview grows from. */
    var pivot by mutableStateOf(Offset.Unspecified)
        private set

    /** The size the next spread opens the text at: the last one the reader chose, or [DEFAULT_REFLOW]. */
    var remembered: Float = remembered?.let { nearestStep(it, ReflowSteps) } ?: DEFAULT_REFLOW
        private set

    /**
     * The page the fingers spread on, while the text shows: on two facing pages or in the vertical list the reader
     * shows this one page alone ([rememberReaderPosition]), and finds the view they left when the text goes.
     */
    var entryPage: Int? = null
        private set

    /** The point under the fingers, for the page on screen to keep there as the text grows ([ReflowAnchor]). */
    var anchor by mutableStateOf<ReflowAnchor?>(null)

    /** Set by the pages: which page lies under a point of the pinched layout, and where on it. */
    internal var spotAt: ((Offset) -> PageSpot)? = null

    /** Set by the page on screen: where in its text a point of the pinched layout lies, before a step. */
    internal var anchorAt: ((Offset) -> ReflowAnchor?)? = null

    // The size the fingers ask for: of the page while it shows, of the text otherwise.
    private var target = 1f

    // Fingers are down in a pinch: the size is the gesture's until they lift.
    private var gesture = false

    // The spring back after a pinch, while it runs.
    private var settling: Job? = null

    // The view the text replaced, and the page the text showed first in its place ([handOff]).
    private var before: Pair<ReadingAnchor, Int>? = null

    val canGrow: Boolean get() = (scale ?: 0f) < ReflowSteps.last()

    /** Takes the size kept in the settings, unless a pinch has the text. */
    fun sync(stored: Float?) {
        if (!gesture) remembered = stored?.let { nearestStep(it, ReflowSteps) } ?: DEFAULT_REFLOW
    }

    /**
     * One step larger ([steps] 1) or smaller (-1), from an accessibility action: from the page, larger opens the text
     * at [remembered]; from the smallest step, smaller returns to the page.
     */
    fun stepBy(
        steps: Int,
        page: Int,
    ): Boolean {
        val current = scale
        val index = current?.let { ReflowSteps.indexOf(it) + steps }
        // Past the largest step the text stays; below the smallest the page returns (null).
        val next = index?.let { ReflowSteps.getOrNull(it.coerceAtMost(ReflowSteps.lastIndex)) }
        when {
            current == null -> {
                if (steps > 0) {
                    entryPage = page
                    scale = remembered
                }
            }

            next == null -> {
                exit()
            }

            else -> {
                scale = next
                commit(next)
            }
        }
        return if (current == null) steps > 0 else next != current
    }

    /** Back to the printed page, from Back, a mode or the automatic scroll that the text does not have. */
    fun exit() {
        if (scale == null) return
        scale = null
        anchor = null
        if (!gesture) preview = 1f
    }

    internal fun begin(at: Offset) {
        gesture = true
        settling?.cancel()
        settling = null
        target = (scale ?: 1f) * preview
        pivot = at
    }

    /**
     * Applies [zoom] around [at]; true when the page turned to text or back, or the text moved to another step. On
     * the printed page the drawing follows the fingers until they pass [ENTER_ZOOM]; in the text the size moves from
     * step to step, and below [EXIT_ZOOM] the printed page comes back.
     */
    internal fun pinch(
        zoom: Float,
        at: Offset,
    ): Boolean {
        pivot = at
        target *= zoom
        val current = scale
        val opens = current == null && target >= ENTER_ZOOM
        val closes = current != null && target < EXIT_ZOOM
        var moved = opens || closes
        when {
            opens -> {
                val spot = spotAt?.invoke(at)
                anchor = ReflowAnchor(fraction = spot?.fraction, y = at.y, page = spot?.page)
                entryPage = spot?.page
                scale = remembered
                // Counted again from the text's size, so the spread that opened it goes on growing it.
                target = remembered
                preview = 1f
            }

            current == null || closes -> {
                if (closes) exit()
                target = target.coerceAtLeast(PAGE_GIVE)
                preview = target
            }

            else -> {
                target = target.coerceAtMost(ReflowSteps.last() * HALF_STEP)
                val step = steppedFrom(current, target, ReflowSteps)
                moved = step != current
                if (moved) {
                    // An anchor the text has not scrolled to yet still says where the fingers are, as a share of the
                    // text: measured now, before that scroll, it would be wrong.
                    if (anchor == null) anchor = anchorAt?.invoke(at)
                    scale = step
                }
                preview = target / step
            }
        }
        return moved
    }

    /** The fingers lifted: the text's size is saved, once, if the pinch left the text at a new one. */
    internal fun end() {
        gesture = false
        scale?.let(::commit)
    }

    /** After [end]: the drawing springs back to the layout. However it stops, the preview is gone afterwards. */
    internal suspend fun springBack() {
        try {
            animate(preview, 1f, animationSpec = spring(stiffness = SETTLE_STIFFNESS)) { value, _ -> preview = value }
        } finally {
            if (!gesture) preview = 1f
        }
    }

    /** The gesture was cancelled with the fingers down: it ends without a spring. */
    internal fun interrupt() {
        end()
        preview = 1f
    }

    internal fun settleIn(job: Job) {
        settling = job
    }

    /**
     * Where the reader position starts when the view changes with the zoom ([rememberReaderPosition]): the page the
     * fingers spread on when the text comes, and when it goes, the view the reader left (the same pair, or the same
     * place in the vertical list) if they did not turn the page meanwhile, else the page they turned to.
     */
    internal fun handOff(anchor: ReadingAnchor): ReadingAnchor {
        val page = entryPage
        return if (zoomed && page != null) {
            if (before == null) before = anchor to page
            ReadingAnchor(page)
        } else {
            val (left, shown) = before ?: (anchor to -1)
            before = null
            entryPage = null
            if (anchor.page == shown) left else anchor
        }
    }

    private fun commit(size: Float) {
        if (size == remembered) return
        remembered = size
        onCommit(size)
    }

    companion object {
        /** The text's sizes: from about the printed page's to two and a half times larger. */
        val ReflowSteps = TextZoomSteps.filter { it >= 1.1f }

        /** The text's size until the reader chooses one: clearly larger than the page, about six words a line. */
        const val DEFAULT_REFLOW = 1.25f

        /** How far the printed page has to be spread before its text takes over. */
        const val ENTER_ZOOM = 1.15f

        /** Below this, the text gives the printed page back. */
        const val EXIT_ZOOM = 1f

        // The printed page yields a little to a pinch, then springs back.
        private const val PAGE_GIVE = 0.92f

        // Half a step past the largest size: the text gives a little, then springs back.
        private const val HALF_STEP = 1.05f

        private const val SETTLE_STIFFNESS = 600f
    }
}

/**
 * The point under the fingers in the text of the page on screen, to put back under them once the text is laid out
 * again: [fraction] of the way down the page's text (when the text replaces the printed page, as far down as the
 * fingers were on that page; `null` if not known), at [y] from the top of the view. Only the text of [page] (its
 * index; `null` for any) takes it: one whose text cannot be read leaves it to no other.
 */
internal data class ReflowAnchor(
    val fraction: Float?,
    val y: Float,
    val page: Int? = null,
)

/**
 * Spreading two fingers on the pages opens their text, and pinching it sizes it ([ReadingZoom]); [canStart] false
 * where the zoom has nothing to do (the page turning, a session, a sheet over the page).
 *
 * @param onStep each change of size or view, for a haptic tick.
 */
internal fun Modifier.pinchToZoomPage(
    zoom: ReadingZoom,
    canStart: () -> Boolean,
    onStep: () -> Unit,
): Modifier =
    pinchGesture(
        key = zoom,
        canStart = canStart,
        onBegin = zoom::begin,
        onPinch = { by, at -> if (zoom.pinch(by, at)) onStep() },
        onEnd = { scope ->
            zoom.end()
            zoom.settleIn(scope.launch { zoom.springBack() })
        },
        onCancel = zoom::interrupt,
    )

/** Draws [zoom]'s preview around the fingers: the page or the text, between two steps. Read in the layer only. */
internal fun Modifier.readingZoomPreview(zoom: ReadingZoom): Modifier =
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

/** Whether the reader in [mode] can open a page's text: the printed pages of reading and tajweed, when not [scrolling]. */
internal fun zoomsIn(
    mode: ReaderMode,
    scrolling: Boolean,
): Boolean = (mode == ReaderMode.READING || mode == ReaderMode.TAJWEED) && !scrolling

/**
 * The reading zoom of a reader: on the printed page at first, opening its text at the size of [size], which it keeps.
 * Whatever needs the printed page (another mode, the automatic scroll: not [zoomable]) gives it back.
 */
@Composable
internal fun rememberReadingZoom(
    size: ReadingZoomSize,
    zoomable: Boolean,
): ReadingZoom {
    val stored by size.stored.collectAsStateWithLifecycle()
    val zoom = remember(size) { ReadingZoom(stored, size::save) }
    LaunchedEffect(zoom, stored) { zoom.sync(stored) }
    LaunchedEffect(zoom, zoomable) { if (!zoomable) zoom.exit() }
    return zoom
}

/** The size the reading zoom opens its text at, as [settings] keep it; `null` until the reader chose one. */
internal class ReadingZoomSize(
    private val settings: ReadingTextSettings,
    private val scope: CoroutineScope,
    private val logger: Logger,
) {
    val stored: StateFlow<Float?> =
        settings.readingZoomScale
            .catch { e ->
                logger.w(e) { "Could not read the reading zoom" }
                emit(null)
            }.stateIn(scope, SharingStarted.Eagerly, initialValue = null)

    fun save(scale: Float) {
        scope.launch {
            attemptOrNull(
                { settings.setReadingZoomScale(scale) },
            ) { e -> logger.w(e) { "Could not save the reading zoom" } }
        }
    }
}

/**
 * Two fingers on the pages: [zoom] shows the text of the page under them, and sizes it. The handler stays on this
 * box, above the pager, which changes from two pages or the vertical list to one page as the text comes: a handler
 * that changed with it would end the pinch midway. The preview's layer comes after it, so that the fingers are
 * measured on the pages as laid out.
 */
@Composable
internal fun Modifier.zoomsPages(
    zoom: ReadingZoom?,
    position: ReaderPosition,
): Modifier {
    if (zoom == null) return this
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(position)
    var size by remember { mutableStateOf(IntSize.Zero) }
    // Facing pages meet at the fold where there is one, not always at the middle ([spreadLayout]).
    val seam = seamStart(LocalWindowShape.current)?.let { with(LocalDensity.current) { it.toPx() } }
    val spine by rememberUpdatedState(seam)
    DisposableEffect(zoom) {
        val spotAt: (Offset) -> PageSpot = { at -> current.spotAt(at, spine ?: (size.width / 2f), size.height) }
        zoom.spotAt = spotAt
        onDispose { if (zoom.spotAt === spotAt) zoom.spotAt = null }
    }
    return onSizeChanged { size = it }
        .pinchToZoomPage(
            zoom = zoom,
            canStart = { !current.moving },
            onStep = { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
        ).readingZoomPreview(zoom)
}
