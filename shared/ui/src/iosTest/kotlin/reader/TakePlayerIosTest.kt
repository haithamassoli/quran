package com.haithamassoli.aywabayan.ui.reader

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create
import platform.Foundation.writeToFile
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TakePlayerIosTest {
    /** A take that ends as it starts can leave a file without a sound. Its review comes without a voice, and comes. */
    @Test
    fun aFileThatCannotBeReadHasNoVoice() =
        runTest {
            assertEquals(1_000, durationOf("take-heard.wav", silence(seconds = 1)))
            assertEquals(0, durationOf("take-empty.wav", silence(seconds = 0)))
            assertEquals(0, durationOf("take-cut.wav", silence(seconds = 1).copyOf(CUT)))
        }

    private suspend fun durationOf(
        name: String,
        file: ByteArray,
    ): Long {
        val path = NSTemporaryDirectory() + name
        file.save(path)
        return openTake(path).run { duration.also { release() } }
    }

    /** A WAV file: one channel, 8,000 samples a second of 16 bits each. */
    private fun silence(seconds: Int): ByteArray {
        val size = seconds * BYTES_A_SECOND
        return "RIFF".encodeToByteArray() + int(HEADER - 8 + size) + "WAVEfmt ".encodeToByteArray() + int(16) +
            // PCM and its one channel, then the bytes and the bits of a sample.
            short(1) + short(1) + int(BYTES_A_SECOND / 2) + int(BYTES_A_SECOND) + short(2) + short(16) +
            "data".encodeToByteArray() + int(size) + ByteArray(size)
    }

    private fun int(value: Int) = ByteArray(Int.SIZE_BYTES) { (value shr (Byte.SIZE_BITS * it)).toByte() }

    private fun short(value: Int) = int(value).copyOf(Short.SIZE_BYTES)

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    private fun ByteArray.save(path: String) =
        usePinned { NSData.create(it.addressOf(0), size.toULong()).writeToFile(path, atomically = true) }

    private companion object {
        const val BYTES_A_SECOND = 16_000
        const val HEADER = 44

        /** Within the header. */
        const val CUT = 20
    }
}
