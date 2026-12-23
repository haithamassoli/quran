package com.haithamassoli.aywabayan.ui.reader

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteOrder

/**
 * Writes the voice of a take to an AAC file as it is spoken: an hour takes about 20 MB, and none of it stays in memory.
 *
 * The recording is a gift on top of the take and must never cost the reader the take. So the microphone never waits
 * for it, and whatever goes wrong (a full disk, an encoder the phone does not give) leaves a review without a player.
 */
internal class VoiceWriter(
    private val file: File,
) {
    private val reads = Channel<ShortArray>(MAX_WAITING)

    /** A read was lost. A recording with a hole in it would accuse the reader of a word they did say. */
    @Volatile
    private var torn = false

    fun offer(pcm: ShortArray) {
        if (reads.trySend(pcm).isFailure) torn = true
    }

    fun close() {
        reads.close()
    }

    /** Runs beside the microphone until [close]; `null` when the voice could not be kept whole. */
    suspend fun write(): TakeRecording? {
        var kept = false
        try {
            kept = withContext(Dispatchers.IO) { encode() } && !torn
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            // Reported by the missing player alone, as below.
        } catch (_: IllegalStateException) {
            // The codec and the muxer report their failures so, a full disk included.
        } catch (_: IllegalArgumentException) {
            // No encoder of this phone takes the format.
        } finally {
            if (!kept) file.delete()
        }
        return if (kept) TakeRecording(file.path) { file.delete() } else null
    }

    /** For a take that ended without a review to give the recording to. */
    fun discard() {
        file.delete()
    }

    private suspend fun encode(): Boolean {
        file.parentFile?.mkdirs()
        val encoder = AacFile(file)
        try {
            for (pcm in reads) {
                if (torn) return false
                encoder.add(pcm)
            }
            return encoder.finish()
        } finally {
            encoder.release()
        }
    }

    private companion object {
        /** Ten seconds of reads: far more than an encoder many times faster than speech ever falls behind. */
        const val MAX_WAITING = 100
    }
}

/** Mono PCM to an `.m4a` file. */
private class AacFile(
    file: File,
) {
    private val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val codec =
        try {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        } catch (e: IOException) {
            muxer.release()
            throw e
        }
    private val info = MediaCodec.BufferInfo()
    private var started = false
    private var track = -1
    private var samples = 0L

    fun add(pcm: ShortArray) {
        start()
        var from = 0
        var waits = 0
        while (from < pcm.size) {
            val index = codec.dequeueInputBuffer(WAIT_MICROS)
            if (index < 0) {
                // The take waits for its recording to end, and must not wait for good.
                check(++waits < MAX_WAITS) { "The encoder is stuck" }
            } else {
                waits = 0
                val buffer = checkNotNull(codec.getInputBuffer(index)).order(ByteOrder.nativeOrder()).asShortBuffer()
                val count = minOf(buffer.remaining(), pcm.size - from)
                buffer.put(pcm, from, count)
                codec.queueInputBuffer(index, 0, count * Short.SIZE_BYTES, time(), 0)
                samples += count
                from += count
            }
            drain()
        }
    }

    /** Whether there is anything to hear. */
    fun finish(): Boolean {
        if (samples == 0L) return false
        var waits = 0
        while (true) {
            val index = codec.dequeueInputBuffer(WAIT_MICROS)
            if (index >= 0) {
                codec.queueInputBuffer(index, 0, 0, time(), MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                break
            }
            check(++waits < MAX_WAITS) { "The encoder is stuck" }
            drain()
        }
        while (!drain(WAIT_MICROS)) check(++waits < MAX_WAITS) { "The encoder is stuck" }
        val written = track >= 0
        // Writes the index of the file: without it nothing plays.
        if (written) muxer.stop()
        return written
    }

    fun release() {
        codec.release()
        muxer.release()
    }

    private fun start() {
        if (started) return
        val format =
            MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            }
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        started = true
    }

    private fun time() = samples * MICROS / SAMPLE_RATE

    /** Moves what is encoded to the file; whether that was the end of it. */
    private fun drain(wait: Long = 0): Boolean {
        while (true) {
            val index = codec.dequeueOutputBuffer(info, wait)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer.addTrack(codec.outputFormat)
                muxer.start()
            } else if (index >= 0) {
                val header = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !header) {
                    muxer.writeSampleData(track, checkNotNull(codec.getOutputBuffer(index)), info)
                }
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
            } else {
                return false
            }
        }
    }

    private companion object {
        const val BIT_RATE = 48_000
        const val MICROS = 1_000_000L
        const val WAIT_MICROS = 10_000L

        /** Three seconds of waits. */
        const val MAX_WAITS = 300
    }
}

/** The cache is in no backup, and the system may empty it when the phone is full. */
internal fun Context.newTakeFile() = File(takeFolder(), "take-${System.currentTimeMillis()}.m4a")

/** Deletes recordings whose review never closed, since the app was closed or stopped under it. Called as it starts. */
fun deleteLeftRecordings(context: Context) {
    context.takeFolder().listFiles()?.forEach { it.delete() }
}

private fun Context.takeFolder() = File(cacheDir, "recitation")
