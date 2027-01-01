package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.data.listening.ArrivingAudio
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.Foundation.writeToFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The system's player, on a recording of which the rest comes later or never. It needs a simulator that is booted, as
 * `pnpm check:changed --ios` uses: one that Gradle starts for the run, as in CI, has no media service and plays nothing.
 */
internal class ArrivingAssetTest {
    private val heard = mutableListOf<String>()
    private val player = createPlatformPlayer(NoControls)
    private val file = silence()
    private val audio = ArrivingAudio(file.size)

    @AfterTest
    fun stop() = player.stop()

    /** Whether a file that is all on the disk plays here. */
    private fun canPlay(): Boolean {
        val path = NSTemporaryDirectory() + "whole-ayah.mp3"
        file.toNSData().writeToFile(path, atomically = true)
        // Without it [stop] does nothing, and the clip would tick on through the other tests.
        player.prepare("", "", 1)
        play(RecitationClip(path))
        waitFor(1)
        val plays = heard.single() == "started"
        if (!plays) println("Skipped: this simulator plays no sound")
        heard.clear()
        return plays
    }

    private fun play(clip: RecitationClip = RecitationClip("/nowhere/ayah.mp3", arriving = audio)) =
        player.play(
            clip,
            onStarted = { heard += "started" },
            onEnded = { heard += "ended" },
            onError = { heard += "failed $it" },
        )

    private fun arrive(until: Int) {
        val start = audio.arrival.value.bytes
        assertTrue(audio.put(start, file.copyOfRange(start, until), until - start))
    }

    /** The player and the arriving sound both live on the main run loop, which a test holds. */
    private fun waitFor(count: Int) {
        val start = TimeSource.Monotonic.markNow()
        while (heard.size < count && start.elapsedNow() < 20.seconds) turn(0.05)
        assertEquals(count, heard.size, "$heard")
    }

    private fun turn(seconds: Double) = NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(seconds))

    @Test
    fun anAyahIsHeardBeforeItIsWholeAndEndsOnlyWhereItReallyEnds() {
        if (!canPlay()) return
        play()
        arrive(file.size / 2)
        waitFor(1)
        // Past the half that is here, and then up to a moment before the end: the voice waits, and has not ended.
        turn(SECONDS / 2.0 + 1.5)
        arrive(file.size - FRAME)
        turn(SECONDS / 2.0 + 1.5)
        assertEquals(listOf("started"), heard)
        arrive(file.size)
        waitFor(2)
        // Repeated, it is heard from its start out of what arrived.
        val kept = RecitationClip("/nowhere/ayah.mp3")
        assertTrue(player.goBackTo(kept, "") { heard += "ended again" })
        waitFor(4)
        assertEquals(listOf("started", "ended", "started", "ended again"), heard)
    }

    @Test
    fun anAyahWhoseLastBytesComeLateEndsOnce() {
        if (!canPlay()) return
        play()
        arrive(file.size - LAST)
        waitFor(1)
        turn(SECONDS + 1.5)
        assertEquals(listOf("started"), heard)
        arrive(file.size)
        waitFor(2)
        // The wait before they came is not taken for the halt at the end of a whole file, and the end not said again.
        turn(0.5)
        assertEquals(listOf("started", "ended"), heard)
    }

    @Test
    fun anAyahThatBreaksOffIsHeardAsFarAsItCameAndFailsInsteadOfEnding() {
        if (!canPlay()) return
        play()
        arrive(file.size / 2)
        waitFor(1)
        audio.fail()
        turn(SECONDS / 4.0)
        assertEquals(listOf("started"), heard)
        waitFor(2)
        assertEquals(listOf("started", "failed null"), heard)

        // Too little came to hear any of it: that is said at once, not after the wait for a slow connection.
        heard.clear()
        val scrap = ArrivingAudio(file.size).apply { put(0, file, FRAME / 2) }
        play(RecitationClip("/nowhere/ayah.mp3", arriving = scrap))
        scrap.fail()
        turn(3.0)
        assertEquals(listOf("failed null"), heard)
    }

    /** Frames of an MP3 without a sound: 128 kbps, 44,100 samples a second, one channel. */
    private fun silence(): ByteArray {
        val frame = byteArrayOf(0xff.toByte(), 0xfb.toByte(), 0x90.toByte(), 0xc4.toByte()).copyOf(FRAME)
        return ByteArray(FRAME * FRAMES_A_SECOND * SECONDS) { frame[it % FRAME] }
    }

    private object NoControls : RemoteControls {
        override val hasNext = false
        override val hasPrevious = false

        override fun play() = Unit

        override fun pause() = Unit

        override fun nextSurah() = Unit

        override fun previousSurah() = Unit

        override fun comingUp(left: Duration) = null

        override fun startOver() = Unit

        override fun giveUpLoading() = Unit
    }

    private companion object {
        const val FRAME = 417

        /** Less than a frame: the voice then waits so close to the end that it could be taken for it. */
        const val LAST = 300
        const val FRAMES_A_SECOND = 38
        const val SECONDS = 4
    }
}
