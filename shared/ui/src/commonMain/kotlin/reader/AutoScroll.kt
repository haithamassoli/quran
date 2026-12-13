package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.practice_faster
import com.haithamassoli.aywabayan.ui.resources.practice_slower
import com.haithamassoli.aywabayan.ui.resources.reader_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_pause_scroll
import com.haithamassoli.aywabayan.ui.resources.reader_scroll_speed
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** At normal speed each full page takes a minute, independent of screen density, rotation and frame rate. */
internal class AutoScroll(
    private val list: LazyListState,
) {
    var playing by mutableStateOf(false)
        private set
    var speed by mutableIntStateOf(NORMAL)
        private set

    val canStart get() = list.canScrollForward
    val canSlow get() = speed > STEP
    val canSpeedUp get() = speed < MAX_SPEED

    fun changeSpeed(faster: Boolean) {
        speed = (speed + if (faster) STEP else -STEP).coerceIn(STEP, MAX_SPEED)
    }

    fun start() {
        playing = canStart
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

    private companion object {
        // Tenths of normal speed, displayed in half steps from 0.5× through 3×.
        const val NORMAL = 10
        const val STEP = 5
        const val MAX_SPEED = 30
        const val MINUTE_NANOS = 60_000_000_000f

        // Never jump past a line to catch up after a stalled frame.
        const val MAX_FRAME_NANOS = 100_000_000L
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

@Composable
internal fun AutoScrollControls(scroll: AutoScroll) {
    val colors = AyWaBayanThemeTokens.colors
    val playing = scroll.playing
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = if (playing) scroll::stop else scroll::start,
            enabled = playing || scroll.canStart,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.iconButtonColors(contentColor = colors.tint),
        ) {
            Icon(
                painterResource(if (playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
                stringResource(if (playing) Res.string.reader_pause_scroll else Res.string.reader_auto_scroll),
            )
        }
        if (playing) {
            TextButton(onClick = { scroll.changeSpeed(false) }, enabled = scroll.canSlow) {
                Text(stringResource(Res.string.practice_slower))
            }
            Text(
                stringResource(Res.string.reader_scroll_speed, secondsLabel(scroll.speed)),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.text,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
            TextButton(onClick = { scroll.changeSpeed(true) }, enabled = scroll.canSpeedUp) {
                Text(stringResource(Res.string.practice_faster))
            }
        }
    }
}
