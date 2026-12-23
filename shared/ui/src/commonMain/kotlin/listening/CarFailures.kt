package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.car_busy
import com.haithamassoli.aywabayan.ui.resources.car_offline
import com.haithamassoli.aywabayan.ui.resources.car_unloaded
import com.haithamassoli.aywabayan.ui.resources.car_unplayed
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.study_close
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.mp.KoinPlatform

/**
 * Why the voice stopped by itself, for Android Auto and CarPlay. The phone's own controls show a failure where the
 * reader looks; a car's screen only goes empty, so it has to be told.
 *
 * Call from the main thread.
 */
object CarFailures {
    private val controller get() = KoinPlatform.getKoin().get<ListeningController>()

    /**
     * What to tell the driver now, or null if nothing failed. [offline] is for a caller that knows the device has no
     * connection at all.
     */
    suspend fun current(offline: Boolean): CarFailure? {
        val message =
            when (controller.state.value.failure) {
                PlaybackFailure.CONNECTION if offline -> Res.string.car_offline
                PlaybackFailure.CONNECTION -> Res.string.car_unloaded
                PlaybackFailure.BUSY -> Res.string.car_busy
                PlaybackFailure.PLAYBACK -> Res.string.car_unplayed
                null -> return null
            }
        return CarFailure(
            getString(message),
            retry = getString(Res.string.pack_retry),
            close = getString(Res.string.study_close),
        )
    }

    /** Tries again from the ayah that failed. */
    suspend fun retry() = CarListening.play(CarChoice.Resume)

    /**
     * Calls [onChange] with true each time the voice stops by itself, see [current], and with false once that no
     * longer holds: another attempt, or the recitation closed. A failure from before the car connected is not told.
     */
    fun watch(onChange: (Boolean) -> Unit): CarWatch {
        val controller = controller
        return CarWatch(
            MainScope().launch {
                controller.state
                    .map { it.failed }
                    .distinctUntilChanged()
                    .drop(1)
                    .collect { onChange(it) }
            },
        )
    }
}

/** Why the voice stopped, in words for a car, and those of the two buttons CarPlay puts under it. */
class CarFailure internal constructor(
    val message: String,
    val retry: String,
    val close: String,
)
