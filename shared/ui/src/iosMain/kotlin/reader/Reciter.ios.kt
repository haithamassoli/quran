package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import org.koin.compose.koinInject

/** Swift owns the SwiftPM engine. Only the requested passage and its results cross the framework boundary. */
interface RecitationHost {
    fun start(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        events: RecitationEvents,
    )

    fun stop()

    fun cancel()

    fun dispose()
}

/** A new sink for each take, called on the main thread. Audio never crosses into Compose. */
class RecitationEvents internal constructor(
    private val emit: (RecitationEvent) -> Unit,
) {
    fun loading(fraction: Float) = emit(RecitationEvent.Loading(fraction))

    fun listening() = emit(RecitationEvent.Listening)

    fun heard(
        surah: Int,
        ayah: Int,
        word: Int,
        startAyah: Int,
        startWord: Int,
    ) = emit(RecitationEvent.Heard(surah, ayah, word, startAyah, startWord))

    fun check(
        id: String,
        surah: Int,
        ayah: Int,
        word: Int,
        errorClass: String,
        confirmed: Boolean,
    ) = emit(RecitationEvent.Check(id, surah, ayah, word, errorClass, confirmed))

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
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        emit: (RecitationEvent) -> Unit,
    ) = host.start(surah, fromAyah, toAyah, RecitationEvents(emit))

    override fun stop() = host.stop()

    override fun cancel() = host.cancel()
}
