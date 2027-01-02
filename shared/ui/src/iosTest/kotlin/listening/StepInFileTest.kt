package com.haithamassoli.aywabayan.ui.listening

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
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** The system's player going to another ayah of the surah file it has. Only a booted simulator plays anything. */
internal class StepInFileTest {
    private val heard = mutableListOf<String>()
    private var startedOver = 0
    private val player = createPlatformPlayer(Controls(), Online())
    private val host = RecitationHost(mapOf("surah" to silence(SECONDS)))

    @AfterTest
    fun stop() {
        player.stop()
        host.close()
    }

    private fun ayah(
        start: Int,
        seconds: Int = 3,
    ) = RecitationClip("http://127.0.0.1:${host.port}/surah.mp3", start * 1_000L, (start + seconds) * 1_000L)

    private fun canPlay(): Boolean {
        val path = NSTemporaryDirectory() + "a-surah.mp3"
        silence(1).toNSData().writeToFile(path, atomically = true)
        play(RecitationClip(path))
        until { heard.isNotEmpty() }
        val plays = heard.firstOrNull() == "started"
        if (!plays) println("Skipped: this simulator plays no sound")
        player.stop()
        heard.clear()
        return plays
    }

    private fun play(
        clip: RecitationClip,
        onEnded: () -> Unit = {},
    ) {
        player.prepare("", "", 1)
        player.play(
            clip,
            onStarted = { heard += "started" },
            onEnded = {
                heard += "ended first"
                onEnded()
            },
            onError = { heard += "failed $it" },
        )
    }

    private fun step(
        clip: RecitationClip,
        name: String,
    ) = player.goBackTo(clip, "") {
        heard += "ended $name"
        // As the controller does, which leaves no end without an answer.
        player.pause()
    }

    private fun until(
        limit: Duration = 20.seconds,
        done: () -> Boolean,
    ) {
        val start = TimeSource.Monotonic.markNow()
        while (!done() && start.elapsedNow() < limit) turn(0.03)
    }

    private fun turn(seconds: Double) = NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(seconds))

    /** Plays the first ayah with the first [seconds] of the file here and no more. */
    private fun playWithOnly(seconds: Int) {
        host.holdBackAt = seconds * BYTES_A_SECOND
        play(ayah(0, seconds = 60))
        until { "started" in heard && host.sent("surah") >= seconds * BYTES_A_SECOND }
        // What came is known to the player a moment later.
        turn(1.5)
    }

    @Test
    fun anAyahThatIsHereIsHeardWithoutAskingForIt() {
        if (!canPlay()) return
        play(ayah(0, seconds = 60))
        until { "started" in heard && host.sent("surah") >= host.size("surah") }
        turn(1.5)
        val asked = host.asked("surah").size
        assertTrue(step(ayah(100), "ahead"))
        until { heard.size == 3 }
        assertTrue(step(ayah(20), "back"))
        until { heard.size == 5 }
        assertEquals(listOf("started", "started", "ended ahead", "started", "ended back"), heard)
        assertEquals(asked, host.asked("surah").size)
    }

    @Test
    fun theLastOfSeveralQuickStepsIsHeard() {
        if (!canPlay()) return
        play(ayah(0, seconds = 60))
        until { "started" in heard && host.sent("surah") >= host.size("surah") }
        turn(1.5)
        for (start in 21..60) {
            assertTrue(step(ayah(start * 3), "${start * 3}"))
            // So that the seek of the one before is on its way, now and then.
            turn(0.031)
        }
        until { "ended 180" in heard }
        assertEquals(listOf("ended 180"), heard.filter { it != "started" })
    }

    /** It is loaded as any other, which tells at once when there is no connection. */
    @Test
    fun anAyahWhoseBeginningIsNotHereIsNotSought() {
        if (!canPlay()) return
        playWithOnly(seconds = 30)
        assertFalse(step(ayah(100), "ahead"))
        assertTrue(step(ayah(20), "here"))
    }

    /** The player lets go of the beginning of a long passage, and fetches it again by itself. */
    @Test
    fun whatIsRepeatedStaysInTheFileThoughItIsNotHereAnyMore() {
        if (!canPlay()) return
        var stays = false
        host.holdBackAt = 30 * BYTES_A_SECOND
        // What was let go of cannot be had here: an ayah that never was here stands in for it.
        play(ayah(0)) { stays = step(ayah(100), "again") }
        until { "ended first" in heard }
        assertTrue(stays)
        host.holdBackAt = Int.MAX_VALUE
        until { "ended again" in heard }
        assertEquals(listOf("started", "ended first", "started", "ended again"), heard)
        assertEquals(0, startedOver)
    }

    /** The voice runs out of what is here, and the connection that would bring more is gone. */
    @Test
    fun anAyahOfWhichOnlyTheBeginningEverComesIsAskedForAnew() {
        if (!canPlay()) return
        playWithOnly(seconds = 30)
        host.refused = "surah"
        assertTrue(step(ayah(26, seconds = 20), "cut"))
        until { startedOver > 0 || "ended cut" in heard }
        assertEquals(1, startedOver)
        assertFalse("ended cut" in heard)
    }

    private class Online : Connection {
        override val isGone = false
        override val mayBeSpent = false

        override fun watch() = Unit

        override fun close() = Unit
    }

    private inner class Controls : RemoteControls {
        override val hasNext = false
        override val hasPrevious = false

        override fun play() = Unit

        override fun pause() = Unit

        override fun nextSurah() = Unit

        override fun previousSurah() = Unit

        override fun comingUp(left: Duration) = null

        override fun startOver() {
            startedOver++
        }

        override fun giveUpLoading() = Unit
    }

    private companion object {
        const val SECONDS = 240

        /** Of the sound. */
        const val BYTES_A_SECOND = 15_846
    }
}
