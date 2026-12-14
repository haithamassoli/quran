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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** At normal speed each full page takes a minute, independent of screen density, rotation and frame rate. */
internal class AutoScroll(
    private val list: LazyListState,
    /** Outlives the list, which goes with the vertical layout: the next session keeps the reader's pace. */
    private val pace: MutableIntState = mutableIntStateOf(NORMAL),
) {
    var playing by mutableStateOf(false)
        private set
    val speed get() = pace.intValue

    val canStart get() = list.canScrollForward
    val canSlow get() = speed > STEP
    val canSpeedUp get() = speed < MAX_SPEED

    fun changeSpeed(faster: Boolean) {
        pace.intValue = (speed + if (faster) STEP else -STEP).coerceIn(STEP, MAX_SPEED)
    }

    fun start() {
        playing = canStart
    }

    /** A list just created for this session knows how far it can scroll only once it is laid out. */
    suspend fun startWhenReady() {
        snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > 0 }
        start()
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
            var previous = withFrameNanos { it }
            var pending = 0f
            while (playing && list.canScrollForward) {
                val now = withFrameNanos { it }
                val height =
                    list.layoutInfo.visibleItemsInfo
                        .firstOrNull()
                        ?.size
                if (list.isScrollInProgress || height == null) break
                pending += distance(height, now - previous)
                if (pending >= 1f) {
                    val pixels = pending.toInt()
                    list.scrollBy(pixels.toFloat())
                    pending -= pixels
                }
                previous = now
            }
        } finally {
            stop()
        }
    }

    companion object {
        // Tenths of normal speed, displayed in half steps from 0.5× through 3×.
        const val NORMAL = 10
        private const val STEP = 5
        private const val MAX_SPEED = 30
        private const val MINUTE_NANOS = 60_000_000_000f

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
    fun controls(scroll: AutoScroll?): (@Composable () -> Unit)? =
        scroll?.takeIf { active }?.let { { AutoScrollBar(it, ::end) } }

    @Composable
    fun StartEffect(scroll: AutoScroll?) {
        LaunchedEffect(scroll, starting) {
            running = scroll
            if (scroll != null && starting) {
                scroll.startWhenReady()
                starting = false
            }
        }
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
