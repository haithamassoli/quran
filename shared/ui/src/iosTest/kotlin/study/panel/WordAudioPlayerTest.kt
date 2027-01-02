package com.haithamassoli.aywabayan.ui.study.panel

import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import com.haithamassoli.aywabayan.ui.listening.RecitationHost
import com.haithamassoli.aywabayan.ui.listening.silence
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.currentTime
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.CoreMedia.CMTimeGetSeconds
import platform.Foundation.NSDate
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSRunLoop
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.Foundation.writeToFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The clips of «استمع وردّد» from a surah file of a host. Only a booted simulator plays anything, and only on iOS 27 is
 * it known that an asset keeps what was read of it: elsewhere there is nothing to see here.
 */
@OptIn(ExperimentalForeignApi::class)
internal class WordAudioPlayerTest {
    private val host = RecitationHost(mapOf("surah" to silence(SURAH_SECONDS)))
    private val source = "http://127.0.0.1:${host.port}/surah.mp3"
    private val players = wordAudioPlayers()
    private var player = players.create()

    @AfterTest
    fun stop() {
        player.release()
        host.close()
    }

    /** Asked of a plain [AVPlayer]: where that plays a file of the device, ours has to play it too. */
    private fun canPlay(): Boolean {
        val isOld = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion < 27 }
        val path = NSTemporaryDirectory() + "a-clip.mp3"
        silence(1).toNSData().writeToFile(path, atomically = true)
        val plain = AVPlayer(uRL = NSURL.fileURLWithPath(path))
        plain.play()
        val isHeard = { CMTimeGetSeconds(plain.currentTime()) > 0.5 }
        if (!isOld) until(done = isHeard)
        val plays = !isOld && isHeard()
        plain.pause()
        if (plays) {
            assertEquals(PlaybackState.IDLE, hear(0, null, path))
        } else {
            println("Skipped: this simulator plays no sound, or is older than iOS 27")
        }
        return plays
    }

    /** As [ListenSession][com.haithamassoli.aywabayan.ui.reader.ListenSession] does: a player for each clip. */
    private fun hear(
        start: Long,
        end: Long?,
        source: String = this.source,
        limit: Duration = 12.seconds,
    ): PlaybackState {
        begin(start, end, source)
        until(limit) { !player.state.value.active }
        return player.state.value.also { player.release() }
    }

    private fun begin(
        start: Long,
        end: Long?,
        source: String = this.source,
    ) {
        player = players.create()
        player.play(source, start, end)
    }

    private fun until(
        limit: Duration = 12.seconds,
        done: () -> Boolean,
    ) {
        val start = TimeSource.Monotonic.markNow()
        while (!done() && start.elapsedNow() < limit) {
            NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.03))
        }
    }

    @Test
    fun repetitionsFetchTheFileOnce() {
        if (!canPlay()) return
        host.delay = 50
        repeat(3) { assertEquals(PlaybackState.IDLE, hear(20_000, 21_500)) }
        // The next ayah, and the one before again.
        assertEquals(PlaybackState.IDLE, hear(21_500, 23_000))
        assertEquals(PlaybackState.IDLE, hear(20_000, 21_500))
        val size = host.size("surah")
        assertTrue(host.sent("surah") < size * 1.5, "${host.sent("surah")} bytes of $size")
    }

    /** A surah file takes up to some 35 MB of memory. */
    @Test
    fun aClosedSessionKeepsNothingOfTheFile() {
        if (!canPlay()) return
        begin(0, 20_000)
        // Once all of it is here, nothing more is asked for.
        until { host.sent("surah") >= host.size("surah") }
        player.release()
        val asked = host.asked("surah").size
        assertEquals(PlaybackState.IDLE, hear(20_000, 21_000))
        assertEquals(asked, host.asked("surah").size)
        players.release()
        assertEquals(PlaybackState.IDLE, hear(20_000, 21_000))
        assertTrue(host.asked("surah").size > asked)
    }

    /**
     * The player's clock runs over what never came, and says that it was heard to its end: the session would pass over an
     * ayah in silence.
     */
    @Test
    fun anAyahThatNeverCameIsNotTakenToBeHeard() {
        if (!canPlay()) return
        for (length in listOf(1_000, 30_000)) {
            host.refused = null
            host.pace = SLOW
            assertEquals(PlaybackState.IDLE, hear(0, 1_000))
            host.refused = "surah"
            assertEquals(PlaybackState.FAILED, hear(200_000, 200_000L + length, limit = 8.seconds))
        }
        host.refused = null
        host.pace = FAST
        assertEquals(PlaybackState.IDLE, hear(200_000, 201_000))
    }

    /** The clock would already run over what is still on its way, and the ayah would lose its beginning. */
    @Test
    fun anAyahStartsOnlyOnceItsBeginningIsHere() {
        if (!canPlay()) return
        host.pace = SLOW
        assertEquals(PlaybackState.IDLE, hear(0, 1_000))
        host.delay = ANSWER_MILLIS
        val asked = TimeSource.Monotonic.markNow()
        begin(200_000, 201_000)
        until { player.state.value == PlaybackState.PLAYING }
        assertEquals(PlaybackState.PLAYING, player.state.value)
        assertTrue(asked.elapsedNow() > ANSWER_MILLIS.milliseconds, "after ${asked.elapsedNow()}")
    }

    @Test
    fun aVoiceThatRunsOutOfWhatIsHereStartsTheAyahOver() {
        if (!canPlay()) return
        host.pace = SLOW
        assertEquals(PlaybackState.IDLE, hear(0, 1_000))
        host.refused = "surah"
        hear(0, 1_000)
        val seconds = host.sent("surah") / BYTES_A_SECOND
        begin(0, (seconds * 1000).toLong() + 4_000)
        until { player.state.value == PlaybackState.PLAYING }
        host.refused = null
        host.pace = FAST
        val asked = host.asked("surah").size
        val states = mutableSetOf<PlaybackState>()
        until((seconds * 2).seconds + 22.seconds) {
            states += player.state.value
            !player.state.value.active
        }
        assertEquals(PlaybackState.IDLE, player.state.value)
        // To the session it is one clip: told of a second loading, it would take the ayah to have failed.
        assertEquals(setOf(PlaybackState.PLAYING, PlaybackState.IDLE), states)
        assertTrue(host.asked("surah").size > asked)
    }

    /** Were an ayah wrongly taken not to be heard, it would otherwise be recited twice at each repetition. */
    @Test
    fun aSessionSharesNoMoreAfterTheSecondClipThatWasNotHeard() {
        if (!canPlay()) return
        repeat(2) {
            host.refused = null
            host.pace = SLOW
            assertEquals(PlaybackState.IDLE, hear(0, 1_000))
            host.refused = "surah"
            assertEquals(PlaybackState.FAILED, hear(200_000, 201_000, limit = 8.seconds))
        }
        host.refused = null
        assertEquals(PlaybackState.IDLE, hear(0, 1_000))
        val asked = host.asked("surah").size
        assertEquals(PlaybackState.IDLE, hear(0, 1_000))
        assertTrue(host.asked("surah").size > asked)
    }

    /** The player goes on by itself, and what was read stays. */
    @Test
    fun aConnectionThatStallsInAnAyahStartsNothingOver() {
        if (!canPlay()) return
        host.holdBackAt = STALLED_AT
        assertEquals(PlaybackState.IDLE, hear(0, 1_000))
        begin(0, (STALLED_AT / BYTES_A_SECOND * 1000).toLong() + 3_000)
        until { player.progress > 0.5f }
        val asked = host.asked("surah")
        // All that is here is heard after some four seconds, and nothing for five more.
        until(9.seconds) { !player.state.value.active }
        assertEquals(PlaybackState.PLAYING, player.state.value)
        host.holdBackAt = Int.MAX_VALUE
        until { !player.state.value.active }
        assertEquals(PlaybackState.IDLE, player.state.value)
        assertEquals(asked, host.asked("surah"))
    }

    @Test
    fun aFileThatIsNotToBeHadFails() {
        if (!canPlay()) return
        assertEquals(PlaybackState.FAILED, hear(0, 1_000, source.replace("surah", "other")))
    }

    private companion object {
        const val SURAH_SECONDS = 240

        /** Of the sound. */
        const val BYTES_A_SECOND = 15_846.0

        /** Bytes a second: little more than the sound takes. */
        const val SLOW = 40_000
        const val FAST = 2_000_000

        /** Until the host answers. */
        const val ANSWER_MILLIS = 1_500

        /** The byte after which nothing comes for a while, some six seconds of sound. */
        const val STALLED_AT = 100_000
    }
}
