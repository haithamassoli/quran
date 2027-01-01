package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemTimeJumpedNotification
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSRunLoop
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import platform.Foundation.writeToFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The system's player going on from one file of a host to the next. Only a booted simulator plays anything, and only
 * iOS 27 or later opens a file ahead: elsewhere there is nothing to see here.
 */
@OptIn(ExperimentalForeignApi::class)
internal class NextFileTest {
    private val heard = mutableListOf<String>()
    private val controls = Controls()
    private val connection = SaidConnection()
    private val player = createPlatformPlayer(controls, connection)
    private val host = RecitationHost(mapOf("now" to silence(NOW_SECONDS), "next" to silence(NEXT_SECONDS)))
    private val next = clip("next")

    @AfterTest
    fun stop() {
        player.stop()
        host.close()
    }

    private fun clip(
        name: String,
        start: Long = 0,
    ) = RecitationClip("http://127.0.0.1:${host.port}/$name.mp3", start)

    /** Whether anything plays here, and is opened ahead. */
    private fun canPlay(): Boolean {
        val isOld = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion < 27 }
        val path = NSTemporaryDirectory() + "a-surah.mp3"
        silence(1).toNSData().writeToFile(path, atomically = true)
        play(RecitationClip(path))
        until { heard.isNotEmpty() }
        val plays = heard.firstOrNull() == "started" && !isOld
        if (!plays) println("Skipped: this simulator plays no sound, or is older than iOS 27")
        player.stop()
        heard.clear()
        return plays
    }

    private fun play(
        clip: RecitationClip,
        onEnded: () -> Unit = {},
    ) {
        // As the controller does. Without it the player's stop() takes nothing to be playing, and releases nothing.
        player.prepare("", "", 1)
        player.play(
            clip,
            onStarted = { heard += "started" },
            onEnded = {
                heard += "ended"
                onEnded()
            },
            onError = { heard += "failed $it" },
        )
    }

    private fun until(
        limit: Duration = 20.seconds,
        done: () -> Boolean,
    ) {
        val start = TimeSource.Monotonic.markNow()
        while (!done() && start.elapsedNow() < limit) turn(0.03)
    }

    private fun turn(seconds: Double) = NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(seconds))

    /** The bytes sent of the next file, once no more of it came for a second: a busy computer lets go late. */
    private fun settled(): Int {
        var sent = -1
        var since = TimeSource.Monotonic.markNow()
        until {
            val now = host.sent("next")
            if (now != sent) since = TimeSource.Monotonic.markNow()
            sent = now
            since.elapsedNow() > 1.seconds
        }
        assertTrue(since.elapsedNow() > 1.seconds, "it goes on being fetched")
        return sent
    }

    /** Plays the first file until its end is near and [next] was opened and let go of. */
    private fun openNext() {
        controls.next = next
        host.paced = "next"
        host.pace = SLOW
        play(clip("now")) { play(next) }
        until { host.asked("next").size >= 2 }
    }

    @Test
    fun theNextFileGoesOnFromWhatWasFetchedOfItAhead() {
        if (!canPlay()) return
        openNext()
        // Its player is gone after the first seconds of sound, and does not read on.
        val ahead = settled()
        assertTrue(ahead in 1..MOST_AHEAD, "$ahead bytes")
        val asked = host.asked("next").size
        until { heard.size == 3 }
        assertEquals(listOf("started", "ended", "started"), heard)
        until { host.asked("next").size > asked }
        val rest = host.asked("next").drop(asked)
        assertTrue(rest.isNotEmpty() && rest.all { it > 0 }, "${host.asked("next")}")
    }

    @Test
    fun aFastConnectionSpendsNothingAhead() {
        if (!canPlay()) return
        host.delay = 0
        controls.next = next
        // A busy computer may be slow to open a file. Not each time.
        val spends =
            (1..ATTEMPTS).all {
                val asked = host.asked("next").size
                heard.clear()
                play(clip("now"))
                until { "ended" in heard }
                host.asked("next").size > asked
            }
        assertFalse(spends)
    }

    @Test
    fun nothingIsOpenedBeforeAllOfThisFileIsHere() {
        if (!canPlay()) return
        host.holdBackAt = host.size("now") - 20_000
        controls.next = next
        play(clip("now"))
        until { "started" in heard }
        turn(2.5)
        assertEquals(emptyList(), host.asked("next"))
        host.holdBackAt = Int.MAX_VALUE
        until { host.asked("next").isNotEmpty() }
        assertTrue(host.asked("next").isNotEmpty())
    }

    @Test
    fun aPauseOrAnotherChoiceLetsGoOfIt() {
        if (!canPlay()) return
        // So slow that it is still being opened.
        host.pace = 4_000
        controls.next = next
        host.paced = "next"
        play(clip("now"))
        until { host.sent("next") > 0 }
        player.pause()
        val paused = settled()

        player.resume()
        until { host.sent("next") > paused }
        assertTrue(host.sent("next") > paused)
        controls.next = null
        settled()
    }

    /** What the reader chose instead needs the connection while it is looked up. */
    @Test
    fun aNewLoadLetsGoOfItBeforeItPlays() {
        if (!canPlay()) return
        host.pace = 4_000
        controls.next = next
        host.paced = "next"
        play(clip("now"))
        until { host.sent("next") > 0 }
        val before = host.sent("next")
        player.prepare("", "", 2)
        // Left alone it would go on to 64 kB.
        assertTrue(settled() - before < 20_000, "${host.sent("next") - before} bytes")
    }

    @Test
    fun anotherFileIsNotHeardFromWhatWasOpened() {
        if (!canPlay()) return
        controls.next = next
        play(clip("now")) { play(clip("now")) }
        until { host.asked("next").size >= 2 }
        turn(1.0)
        val before = host.asked("now").size
        until { heard.size == 3 }
        assertEquals(listOf("started", "ended", "started"), heard)
        assertTrue(host.asked("now").size > before)
    }

    @Test
    fun aFileThatDidNotOpenIsAskedForAnew() {
        if (!canPlay()) return
        host.refused = "next"
        controls.next = next
        play(clip("now")) {
            host.refused = null
            play(next)
        }
        until { heard.size == 3 }
        assertEquals(listOf("started", "ended", "started"), heard)
    }

    @Test
    fun aConnectionLostAsTheVoiceGoesOnIsAskedAgain() {
        if (!canPlay()) return
        var sent = 0
        controls.again = {
            sent = host.sent("next")
            host.refused = null
            play(next)
        }
        openNext()
        settled()
        host.refused = "next"
        // The voice runs out of what is here after some seconds, and is heard again once the file is asked for anew.
        until(40.seconds) { heard.size == 4 }
        assertEquals(listOf("started", "ended", "started", "started"), heard)
        until { host.sent("next") > sent }
        assertTrue(host.sent("next") > sent)
    }

    /** The system may say so before the player looks. Said here in its place: no host makes it say so each time. */
    @Test
    fun aFileToldToHaveFailedIsAskedForAnewOnce() {
        if (!canPlay()) return
        val center = NSNotificationCenter.defaultCenter
        val items = mutableSetOf<Any?>()
        val observer =
            center.addObserverForName(AVPlayerItemTimeJumpedNotification, null, NSOperationQueue.mainQueue) {
                items += it?.`object`
            }
        var again = 0
        controls.again = { again++ }
        openNext()
        settled()
        host.refused = "next"
        until { heard.size == 3 }
        turn(0.1)
        center.removeObserver(observer)

        // Only the one that is heard is still listened to.
        fun tell() = items.forEach { center.postNotificationName(AVPlayerItemFailedToPlayToEndTimeNotification, it) }
        tell()
        turn(0.1)
        assertEquals(1, again)
        assertEquals(listOf("started", "ended", "started"), heard)
        tell()
        turn(0.1)
        assertEquals(1, again)
        assertEquals("failed null", heard.last())
    }

    /** An outage that swallows the request: what goes on after it must not wait for the answer. */
    @Test
    fun aFileWhoseOpeningHangsIsAskedForAnew() {
        if (!canPlay()) return
        host.hanging = "next"
        controls.next = next
        play(clip("now")) {
            host.hanging = null
            play(next)
        }
        until { "ended" in heard }
        assertTrue(host.asked("next").isNotEmpty())
        until(4.seconds) { heard.size == 3 }
        assertEquals(listOf("started", "ended", "started"), heard)
    }

    @Test
    fun lowDataModeSpendsNothingAhead() {
        if (!canPlay()) return
        connection.mayBeSpent = false
        controls.next = next
        play(clip("now"))
        until { "ended" in heard }
        assertEquals(emptyList(), host.asked("next"))
    }

    /** As without anything opened: the reader is told at once, and hears no beginning that breaks off. */
    @Test
    fun aConnectionThatIsGoneAtTheChangeFailsAtOnce() {
        if (!canPlay()) return
        openNext()
        settled()
        connection.isGone = true
        host.refused = "next"
        until { heard.size == 3 }
        assertEquals(listOf("started", "ended", "failed null"), heard)
    }

    @Test
    fun aConnectionGoneAfterTheChangeIsNotWaitedForInSilence() {
        if (!canPlay()) return
        var again: TimeSource.Monotonic.ValueTimeMark? = null
        controls.again = { again = TimeSource.Monotonic.markNow() }
        openNext()
        val here = settled()
        host.refused = "next"
        until { heard.size == 3 }
        val start = TimeSource.Monotonic.markNow()
        connection.isGone = true
        until(40.seconds) { again != null }
        val silent = assertNotNull(again) - start - (here / BYTES_A_SECOND).seconds
        assertTrue(silent < 1.5.seconds, "$silent")
    }

    /** From then on it is a surah like any other, whose stalls are waited for. */
    @Test
    fun aStallAfterTheRestBeganToArriveStartsNothingOver() {
        if (!canPlay()) return
        var isStartedOver = false
        controls.again = { isStartedOver = true }
        openNext()
        val here = settled()
        host.holdBackAt = here + 60_000
        until { heard.size == 3 }
        // All that is here is heard, and the voice then waits for longer than one that was only opened ahead.
        turn((here + 60_000) / BYTES_A_SECOND + 4.0)
        assertFalse(isStartedOver)
        assertEquals(listOf("started", "ended", "started"), heard)
    }

    private class SaidConnection : Connection {
        override var isGone = false
        override var mayBeSpent = true

        override fun watch() = Unit

        override fun close() = Unit
    }

    private class Controls : RemoteControls {
        var next: RecitationClip? = null
        override val hasNext = false
        override val hasPrevious = false

        override fun play() = Unit

        override fun pause() = Unit

        override fun nextSurah() = Unit

        override fun previousSurah() = Unit

        override fun comingUp(left: Duration) = next

        var again: () -> Unit = {}

        override fun startOver() = again()

        override fun giveUpLoading() = Unit
    }

    private companion object {
        const val ATTEMPTS = 3
        const val NOW_SECONDS = 10
        const val NEXT_SECONDS = 240

        /** Of the sound. */
        const val BYTES_A_SECOND = 15_846.0

        /** Bytes a second, 1.6 Mbps. */
        const val SLOW = 200_000

        /** 64 kB, and what is on the way until the player is stopped. */
        const val MOST_AHEAD = 200_000
    }
}
