package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.wird.WirdClock
import com.haithamassoli.aywabayan.core.wird.WirdDoing
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.goalOn
import com.haithamassoli.aywabayan.core.wird.pace
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.hifz.localDay
import com.haithamassoli.aywabayan.ui.hifz.localDays
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Writes down the time and the pages read, for the wird. One for the whole app and not one a screen: from the mushaf to
 * the tafsir and back is one reading, and a page seen twice for ten seconds is read once.
 *
 * Nothing is counted before there is a wird: the app keeps no record of a reading nobody asked it to follow.
 */
internal class WirdCounter(
    private val wird: WirdRepository,
    private val logger: Logger,
    private val now: () -> Long =
        TimeSource.Monotonic.markNow().let { start ->
            { start.elapsedNow().inWholeMilliseconds }
        },
    private val today: () -> Int = ::localDay,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val clock = WirdClock()
    private var screen: Any? = null

    private val mutableFinished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The reading that was just written down was the last of the day's portions. */
    val finished: SharedFlow<Unit> = mutableFinished.asSharedFlow()

    /** The first wird of today, for its ring over the page; `null` without one and during a pause. */
    val main: StateFlow<WirdStand?> =
        combine(wird.record, localDays()) { record, local ->
            val day = record.today(local)
            wirdOn(record, day, day).takeUnless { it.paused }?.main
        }.flowOn(Dispatchers.Default)
            .catch { e -> logger.w(e) { "Could not read the wird for its ring" } }
            .stateIn(scope, SharingStarted.WhileSubscribed(KEEP_MILLIS), initialValue = null)

    /** [screen] shows [doing] with [pages] in view, turned [byReader] or by themselves while they scroll. */
    fun show(
        screen: Any,
        doing: WirdDoing,
        pages: List<Int>,
        byReader: Boolean = true,
    ) {
        this.screen = screen
        clock.show(doing, pages, now(), byReader)
    }

    /** Only the screen last shown can end the reading: one closing under the next does not. */
    fun leave(screen: Any) {
        if (this.screen !== screen) return
        this.screen = null
        clock.show(null, emptyList(), now())
        scope.launch { write() }
    }

    fun touch() = clock.touch(now())

    /** Keeps the clock going while a screen shows something that counts. */
    suspend fun keep() {
        while (true) {
            repeat(ASKS_A_WRITE) {
                delay(ASKED)
                clock.waiting(now())
            }
            // Not cut short by the screen that leaves: what was taken out of the clock is nowhere else.
            scope.launch { write() }.join()
        }
    }

    private suspend fun write() {
        val day = today()
        val read = clock.take(now(), day) ?: return
        logger.attempt("save what was read of the wird") {
            // An edit that changes nothing still has the store read its whole file: without a wird there is none.
            val known = wird.record.first()
            if (!known.follows(day)) {
                clock.paced(known.pace(day))
                return@attempt
            }
            var done = false
            val record =
                wird.update { before ->
                    if (!before.follows(day)) return@update before
                    before.after(read, day).also { done = !before.isDone(day) && it.isDone(day) }
                }
            clock.paced(record.pace(day))
            if (done) mutableFinished.tryEmit(Unit)
        }
    }

    private fun WirdRecord.follows(day: Int) = WirdKind.entries.any { goalOn(it, today(day)) != null }

    private fun WirdRecord.isDone(day: Int) = today(day).let { wirdOn(this, it, it).done }

    private companion object {
        /** The clock takes a longer gap between two questions for a device that slept. */
        val ASKED = 10.seconds
        const val ASKS_A_WRITE = 3
        const val KEEP_MILLIS = 5_000L
    }
}

/**
 * Counts what this screen shows while the reader is in front of it: [doing], or nothing while that is `null`. The
 * [pages] are asked for as they turn.
 */
@Composable
internal fun WirdCountEffect(
    doing: WirdDoing?,
    byReader: Boolean = true,
    pages: () -> List<Int> = { emptyList() },
) {
    val counter = koinInject<WirdCounter>()
    val screen = remember { Any() }
    val lifecycle = LocalLifecycleOwner.current
    val current by rememberUpdatedState(pages)
    if (doing == null) return
    LaunchedEffect(counter, lifecycle, doing, byReader) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            launch { snapshotFlow { current() }.collect { counter.show(screen, doing, it, byReader) } }
            launch { counter.keep() }
            try {
                awaitCancellation()
            } finally {
                counter.leave(screen)
            }
        }
    }
}

/** Every touch is a sign of a reader. Seen before what it is for takes it, and left to that. */
@Composable
internal fun Modifier.countsTouches(): Modifier {
    val counter = koinInject<WirdCounter>()
    return pointerInput(counter) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                counter.touch()
            }
        }
    }
}
