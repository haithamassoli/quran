package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.practice_faster
import com.haithamassoli.aywabayan.ui.resources.practice_slower
import com.haithamassoli.aywabayan.ui.resources.reader_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_pause_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_scroll_speed
import com.haithamassoli.aywabayan.ui.resources.reader_stop_scroll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What an [AutoScroll] moves: the list on screen, and what follows its end. The mushaf's vertical list ([MushafList])
 * is one list of all the pages; the text mushaf ([TextPagesScroll]) has a list for each page, in a pager.
 */
internal interface ScrollSurface {
    /** The list that scrolls now; `null` until one is laid out. */
    val list: LazyListState?

    /** The height normal speed scrolls in a minute: one page; `null` while it cannot be told. */
    fun pageHeight(list: LazyListState): Int?

    /** At the end of [list], how much longer the last lines stay, as a distance at the same pace. */
    fun dwell(list: LazyListState): Float = 0f

    /** Whether there is more after [list]: another page to open. */
    val hasNext: Boolean get() = false

    /** Something else is moving the pages, a finger on the pager: the session pauses. */
    val interrupted: Boolean get() = false

    /** Opens what follows [list] at its top; false when nothing does or it could not be opened. */
    suspend fun next(): Boolean = false
}

/** The mushaf in one column ([ReaderPosition.list]): an item is a page, and the end of page 604 is the end. */
internal class MushafList(
    override val list: LazyListState,
) : ScrollSurface {
    override fun pageHeight(list: LazyListState): Int? =
        list.layoutInfo.visibleItemsInfo
            .firstOrNull()
            ?.size
}

/** At normal speed each full page takes a minute, independent of screen density, rotation and frame rate. */
internal class AutoScroll(
    private val surface: ScrollSurface,
    /** Outlives the list, which goes with the vertical layout: the next session keeps the reader's pace. */
    private val pace: MutableIntState = mutableIntStateOf(NORMAL),
) {
    constructor(list: LazyListState, pace: MutableIntState = mutableIntStateOf(NORMAL)) : this(MushafList(list), pace)

    var playing by mutableStateOf(false)
        private set
    val speed get() = pace.intValue

    val canStart get() = surface.list?.canScrollForward == true || surface.hasNext
    val canSlow get() = speed > STEP
    val canSpeedUp get() = speed < MAX_SPEED

    fun changeSpeed(faster: Boolean) {
        pace.intValue = (speed + if (faster) STEP else -STEP).coerceIn(STEP, MAX_SPEED)
    }

    fun start() {
        playing = canStart
    }

    /**
     * A list just created for this session knows how far it can scroll only once it is laid out. And what still moves
     * the pages, a turn of the recitation or the reader's own fling, would end the scroll at its first frame ([run]).
     */
    suspend fun awaitReady() {
        snapshotFlow {
            val list = surface.list
            list != null && list.layoutInfo.totalItemsCount > 0 && !list.isScrollInProgress && !surface.interrupted
        }.first { it }
    }

    fun stop() {
        playing = false
    }

    fun distance(
        pageHeight: Int,
        elapsedNanos: Long,
    ): Float = pageHeight * (speed.toFloat() / NORMAL) * (elapsedNanos.coerceAtMost(MAX_FRAME_NANOS) / MINUTE_NANOS)

    // Release the list between frames. Holding a scroll mutation would consume a tap meant to hide the bars.
    // A manual drag or fling takes over immediately, even when it starts between two whole pixels.
    suspend fun run() {
        try {
            previous = withFrameNanos { it }
            var reading: LazyListState? = null
            while (playing) {
                val now = withFrameNanos { it }
                val list = surface.list
                // Another page, whoever opened it, is read from its start.
                if (list !== reading) {
                    pending = 0f
                    read = 0f
                    reading = list
                }
                val step =
                    list
                        ?.takeUnless { it.isScrollInProgress || surface.interrupted }
                        ?.let(surface::pageHeight)
                        ?.let { distance(it, now - previous) }
                previous = now
                if (list == null || step == null || !advance(list, step)) break
            }
        } finally {
            stop()
        }
    }

    /** The time of the last frame counted. */
    private var previous = 0L

    // Fractions of a pixel not scrolled yet, and the share of a page's last screen that has been read, from 0 to 1: a
    // share stays true when the text changes its size meanwhile, where a distance would not.
    private var pending = 0f
    private var read = 0f

    /** One frame: scrolls on, or lets the last lines be read and opens the next page. `false` ends the scroll. */
    private suspend fun advance(
        list: LazyListState,
        step: Float,
    ): Boolean =
        if (list.canScrollForward) {
            scrollOn(list, step)
            true
        } else {
            waitOrTurn(list, step)
        }

    private suspend fun scrollOn(
        list: LazyListState,
        step: Float,
    ) {
        read = 0f
        pending += step
        if (pending >= 1f) {
            val pixels = pending.toInt()
            list.scrollBy(pixels.toFloat())
            pending -= pixels
        }
    }

    // The last lines have only just come into view: they keep it as long as the lines before them.
    private suspend fun waitOrTurn(
        list: LazyListState,
        step: Float,
    ): Boolean {
        val dwell = surface.dwell(list)
        if (dwell > 0f) {
            read += step / dwell
            if (read < 1f) return rest(list)
        }
        read = 0f
        pending = 0f
        return surface.next()
    }

    /**
     * Sleeps while the last lines are read, instead of asking for a frame every few milliseconds to count the time: a
     * page that fits the screen stands still for a minute at normal speed, for two at the slowest. Wakes early for
     * whatever changes the wait: the pace, the text's size or the list itself. `false` when the reader took over.
     */
    private suspend fun rest(list: LazyListState): Boolean {
        val height = surface.pageHeight(list) ?: return false
        val perNano = height * (speed.toFloat() / NORMAL) / MINUTE_NANOS / surface.dwell(list)
        val left = (1f - read) / perNano
        val before = restState(list)
        val woken =
            withTimeoutOrNull((left / NANOS_PER_MILLI).toLong().coerceAtLeast(1)) {
                snapshotFlow { restState(list) }.first { it != before }
            }
        val now = withFrameNanos { it }
        read += perNano * (now - previous)
        previous = now
        return woken?.interrupted != true
    }

    private fun restState(list: LazyListState) =
        RestState(
            speed = speed,
            list = surface.list,
            height = surface.pageHeight(list),
            dwell = surface.dwell(list),
            scrolls = list.canScrollForward,
            interrupted = !playing || list.isScrollInProgress || surface.interrupted,
        )

    /** What the length of a [rest] depends on. */
    private data class RestState(
        val speed: Int,
        val list: LazyListState?,
        val height: Int?,
        val dwell: Float,
        val scrolls: Boolean,
        val interrupted: Boolean,
    )

    companion object {
        // Tenths of normal speed, displayed in half steps from 0.5× through 3×.
        const val NORMAL = 10
        private const val STEP = 5
        private const val MAX_SPEED = 30
        private const val MINUTE_NANOS = 60_000_000_000f
        private const val NANOS_PER_MILLI = 1_000_000f

        // Never jump past a line to catch up after a stalled frame.
        private const val MAX_FRAME_NANOS = 100_000_000L
    }
}

/**
 * One automatic scroll, from «التمرير التلقائي» to ✕. The page scrolls vertically while it lasts, then returns to
 * the reader's own direction. It comes back paused after the system restores the screen: nothing moves unless it was
 * asked to.
 */
@Stable
internal class ScrollSession(
    active: MutableState<Boolean>,
) {
    var active by active
        private set
    private var starting by mutableStateOf(false)
    private var running: AutoScroll? = null

    fun begin() {
        active = true
        starting = true
    }

    fun end() {
        active = false
        starting = false
        // A reader who always scrolls vertically keeps the list: ending the session must also stop it.
        running?.stop()
    }

    /** The controls of the running session, for the foot of the page. */
    fun controls(scroll: AutoScroll?): SessionControls? =
        if (scroll != null && active) SessionControls(listening = false) { AutoScrollBar(scroll, ::end) } else null

    @Composable
    fun StartEffect(position: ReaderPosition) {
        LaunchedEffect(position, starting) { start(position.autoScroll, position::rest) }
    }

    /** @param rest waits until the pages stand still, also the ones beside the text, which turn before it. */
    suspend fun start(
        scroll: AutoScroll?,
        rest: suspend () -> Unit,
    ) {
        running = scroll
        if (scroll == null || !starting) return
        rest()
        scroll.awaitReady()
        // ✕ ends the wait only with the next composition, and the pages may come to rest before it.
        if (!starting) return
        scroll.start()
        starting = false
    }
}

@Composable
internal fun AutoScrollEffect(
    scroll: AutoScroll,
    obscured: Boolean,
) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (scroll.playing) {
        LaunchedEffect(scroll, obscured, lifecycle) {
            if (obscured || lifecycle != Lifecycle.State.RESUMED) scroll.stop() else scroll.run()
        }
    }
}

/** Stays at the foot of the page for the whole session, so stopping never takes two taps. */
@Composable
internal fun AutoScrollBar(
    scroll: AutoScroll,
    close: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val playing = scroll.playing
    SessionBar(close, stringResource(Res.string.reader_stop_scroll)) {
        // Large text scrolls between the two buttons, which always stay in reach.
        BoxWithConstraints(Modifier.weight(1f)) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.reader_auto_scroll),
                    color = colors.text,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
                Pace(scroll)
            }
        }
        SessionPlayButton(
            playing,
            stringResource(if (playing) Res.string.reader_pause_scroll else Res.string.reader_auto_scroll),
            enabled = playing || scroll.canStart,
            onClick = if (playing) scroll::stop else scroll::start,
        )
    }
}

@Composable
private fun Pace(scroll: AutoScroll) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PaceButton(Res.string.practice_slower, scroll.canSlow) { scroll.changeSpeed(false) }
        Text(
            stringResource(Res.string.reader_scroll_speed, secondsLabel(scroll.speed)),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = AyWaBayanThemeTokens.colors.text,
            style = MaterialTheme.typography.labelLargeEmphasized,
        )
        PaceButton(Res.string.practice_faster, scroll.canSpeedUp) { scroll.changeSpeed(true) }
    }
}

@Composable
private fun PaceButton(
    label: StringResource,
    enabled: Boolean,
    change: () -> Unit,
) {
    TextButton(
        onClick = change,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Text(stringResource(label))
    }
}
