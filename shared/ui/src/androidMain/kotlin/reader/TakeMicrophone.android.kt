package com.haithamassoli.aywabayan.ui.reader

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import dev.tilawa.TilawaSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/*
 * The microphone of a take. The SDK has one, `listen()`, but gives none of its audio back, and the review plays the
 * reader's own voice. So this one reads the same way (the same source, rate and length of a read) and hands each read
 * to the session and to the recording.
 */

/** The phone recognizes slower than the reader recites, by more than it can catch up with. */
internal class EngineBehindException : Exception()

/**
 * Sends the microphone to the session, and to [voice], until [stop]; returns once the session has taken all of it.
 * [started] tells that the microphone is open. Throws [IllegalStateException] when it does not open or stops by itself.
 */
internal suspend fun TilawaSession.capture(
    stop: CompletableDeferred<Unit>,
    voice: VoiceWriter?,
    started: () -> Unit,
) = coroutineScope {
    val speech = Channel<FloatArray>(MAX_BEHIND)
    val open = CompletableDeferred<Unit>()
    val reader =
        launch(Dispatchers.IO) {
            val microphone = openMicrophone()
            try {
                microphone.startRecording()
                check(microphone.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "The microphone is taken" }
                open.complete(Unit)
                val pcm = ShortArray(READ)
                while (isActive && !stop.isCompleted) {
                    val count = microphone.read(pcm, 0, pcm.size)
                    check(count >= 0) { "The microphone stopped: $count" }
                    voice?.offer(pcm.copyOf(count))
                    val taken = speech.trySend(FloatArray(count) { pcm[it] / FULL_SCALE }).isSuccess
                    if (!taken) throw EngineBehindException()
                }
            } finally {
                microphone.release()
                speech.close()
                voice?.close()
            }
        }
    open.await()
    started()
    for (samples in speech) pushAudio(samples, SAMPLE_RATE)
    reader.join()
}

/**
 * VOICE_RECOGNITION is specified without echo cancellation, noise suppression or gain control, which the models were
 * not trained with.
 */
@SuppressLint("MissingPermission") // The reciter asks for it before each take.
private fun openMicrophone(): AudioRecord {
    val channel = AudioFormat.CHANNEL_IN_MONO
    val encoding = AudioFormat.ENCODING_PCM_16BIT
    // In bytes: at least half a second, for a phone busy with something else between two reads.
    val buffer = maxOf(AudioRecord.getMinBufferSize(SAMPLE_RATE, channel, encoding), SAMPLE_RATE)
    val source = MediaRecorder.AudioSource.VOICE_RECOGNITION
    val microphone = AudioRecord(source, SAMPLE_RATE, channel, encoding, buffer)
    if (microphone.state != AudioRecord.STATE_INITIALIZED) {
        microphone.release()
        error("Could not open the microphone")
    }
    return microphone
}

/** Tilawa's rate, and plenty for a voice. */
internal const val SAMPLE_RATE = 16_000

/** 100 ms. */
private const val READ = SAMPLE_RATE / 10

/** A minute of reads waiting for the recognizer. */
private const val MAX_BEHIND = 600

private const val FULL_SCALE = 32_768f
