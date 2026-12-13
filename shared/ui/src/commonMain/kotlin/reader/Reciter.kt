package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable

/** One take at a time. Deliver events on the main thread, including the last decisions before [RecitationEvent.Ended]. */
internal interface Reciter {
    fun start(
        surah: Int,
        fromAyah: Int,
        toAyah: Int,
        emit: (RecitationEvent) -> Unit,
    )

    /** Stop the microphone and drain decisions. */
    fun stop()

    /** Discard an interrupted take, including outstanding permission and download callbacks. */
    fun cancel()
}

internal sealed interface RecitationEvent {
    data class Loading(
        val fraction: Float,
    ) : RecitationEvent

    data object Listening : RecitationEvent

    /** The best observed word while locked. Numbers are Tilawa's, before mapping to the printed page. */
    data class Heard(
        val surah: Int,
        val ayah: Int,
        val word: Int,
        val startAyah: Int = ayah,
        val startWord: Int = word,
    ) : RecitationEvent

    /** Send confirmed warnings and any subsequent retractions with the same id. */
    data class Check(
        val id: String,
        val surah: Int,
        val ayah: Int,
        val word: Int,
        val errorClass: String,
        val confirmed: Boolean,
    ) : RecitationEvent

    data object Ended : RecitationEvent

    enum class Failure : RecitationEvent { DENIED, MICROPHONE, LOAD, ENGINE }
}

/** Retain the engine across takes in practice mode and release it on disposal. */
@Composable
internal expect fun rememberReciter(): Reciter
