package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import org.koin.compose.koinInject

/** Swift owns the SwiftPM engine. Only the requested passage and its results cross the framework boundary. */
interface RecitationHost {
    /** [pronunciation] asks Tilawa's Pronunciation Mode for this take. */
    fun start(
        passage: RecitationPassage?,
        pronunciation: Boolean,
        events: RecitationEvents,
    )

    fun stop()

    /** The sound and the vibration of «وضع المعلّم», while the microphone records. */
    fun alert()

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
    ) = emit(recitationPosition(state, held, observed, hypotheses, start))

    fun check(
        id: String,
        location: RecitationLocation,
        errorClass: String,
        state: String,
        due: Boolean,
    ) {
        location.decision(id, errorClass, state, due)?.let(emit)
    }

    /** Something else took the microphone and did not give it back. What was heard is still worth a review. */
    fun interrupted() = emit(RecitationEvent.StopRequested)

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
    override fun start(
        passage: Passage?,
        pronunciation: Boolean,
        // iOS lets a recording that began on the screen go on after it (UIBackgroundModes: audio). Nothing to prepare.
        background: Boolean,
        emit: (RecitationEvent) -> Unit,
    ) = host.start(passage?.let(::RecitationPassage), pronunciation, RecitationEvents(emit))

    override fun stop() = host.stop()

    override fun alert() = host.alert()

    override fun cancel() = host.cancel()
}
