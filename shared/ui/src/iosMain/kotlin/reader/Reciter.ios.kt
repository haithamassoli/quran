package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.core.practice.TILAWA_ASSET_BASE
import com.haithamassoli.aywabayan.data.recitation.fetchTilawaModel
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import platform.Foundation.NSFileManager

/** [TILAWA_ASSET_BASE] for Swift: the framework exports what `shared/ui` declares, not what `shared/core` does. */
val tilawaAssetBase: String get() = TILAWA_ASSET_BASE

/**
 * One call of [fetchTilawaModel] for Swift, where a cancelled task does not cancel the Kotlin function it waits for:
 * [cancel] does. [run] returns only once nothing writes to the folder any more.
 */
class TilawaModelDownload {
    private val job = Job()

    // Any other exception would end the app.
    @Throws(Exception::class)
    suspend fun run(
        folder: String,
        onProgress: (Float) -> Unit,
    ): Boolean = withContext(job) { fetchTilawaModel(folder, onProgress) }

    fun cancel() = job.cancel()
}

/** Swift owns the SwiftPM engine. Only the requested passage and its results cross the framework boundary. */
interface RecitationHost {
    /**
     * [classes] are the error classes of Tilawa's Pronunciation Mode this take checks; none leaves it off. With [record]
     * the voice is kept for the review ([RecitationEvents.recorded]).
     */
    fun start(
        passage: RecitationPassage?,
        classes: List<String>,
        record: Boolean,
        events: RecitationEvents,
    )

    fun stop()

    /** The sound of «وضع المعلّم», and with [vibrate] its vibration, while the microphone records. */
    fun alert(vibrate: Boolean)

    /** One short vibration, for a mistake the take goes on after. */
    fun nudge()

    fun cancel()

    fun dispose()
}

/** A nullable object distinguishes free recitation from a range without reserving a surah number. */
class RecitationPassage internal constructor(
    passage: Passage,
) {
    val surah = passage.surah
    val fromAyah = passage.from
    val toAyah = passage.to
}

/** A new sink for each take, called on the main thread. Audio never crosses into Compose. */
class RecitationEvents internal constructor(
    private val emit: (RecitationEvent) -> Unit,
) {
    fun loading(fraction: Float) = emit(RecitationEvent.Loading(fraction))

    fun listening() = emit(RecitationEvent.Listening)

    fun position(
        state: String,
        held: Boolean,
        observed: List<RecitationLocation>,
        hypotheses: List<RecitationLocation>,
        start: RecitationLocation?,
        withdrawn: List<RecitationLocation>,
    ) {
        if (withdrawn.isNotEmpty()) emit(RecitationEvent.Withdrawn(withdrawn))
        emit(recitationPosition(state, held, observed, hypotheses, start))
    }

    fun check(
        id: String,
        location: RecitationLocation,
        errorClass: String,
        state: String,
        due: Boolean,
        expected: String?,
        observed: String?,
        json: String,
    ) {
        location.decision(id, errorClass, state, due, expected to observed, json)?.let(emit)
    }

    /** Something else took the microphone and did not give it back. What was heard is still worth a review. */
    fun interrupted() = emit(RecitationEvent.StopRequested)

    /** The voice of the take, a file at [path]; before [ended]. The review deletes it. */
    @OptIn(ExperimentalForeignApi::class)
    fun recorded(path: String) =
        emit(
            RecitationEvent.Recorded(
                TakeRecording(path) { NSFileManager.defaultManager.removeItemAtPath(path, error = null) },
            ),
        )

    fun ended() = emit(RecitationEvent.Ended)

    fun denied() = emit(RecitationEvent.Failure.DENIED)

    fun microphoneFailed() = emit(RecitationEvent.Failure.MICROPHONE)

    fun loadFailed() = emit(RecitationEvent.Failure.LOAD)

    fun engineFailed() = emit(RecitationEvent.Failure.ENGINE)
}

@Composable
internal actual fun rememberReciter(): Reciter {
    val host = koinInject<RecitationHost>()
    DisposableEffect(host) { onDispose(host::dispose) }
    return remember(host) { IosReciter(host) }
}

private class IosReciter(
    private val host: RecitationHost,
) : Reciter {
    // iOS lets a recording that began on the screen go on after it (UIBackgroundModes: audio): the request's
    // `background` leaves nothing to prepare.
    override fun start(
        request: TakeRequest,
        emit: (RecitationEvent) -> Unit,
    ) = host.start(
        passage = request.passage?.let(::RecitationPassage),
        classes = request.checks.flatMap { it.classes },
        record = request.record,
        events = RecitationEvents(emit),
    )

    override fun stop() = host.stop()

    override fun alert(vibrate: Boolean) = host.alert(vibrate)

    override fun nudge() = host.nudge()

    override fun cancel() = host.cancel()
}
