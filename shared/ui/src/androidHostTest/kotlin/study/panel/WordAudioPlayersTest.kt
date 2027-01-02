package com.haithamassoli.aywabayan.ui.study.panel

import android.media.MediaPlayer
import android.os.Handler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The clips of «استمع وردّد», each played as the session does it: a player is asked for, and let go after the clip. */
internal class WordAudioPlayersTest {
    private val players = wordAudioPlayers()
    private val phone get() = MediaPlayer.all.last()

    init {
        MediaPlayer.all.clear()
    }

    private fun begin(
        start: Long,
        source: String = SURAH,
    ) = players.create().also { it.play(source, start, start + LENGTH) }

    private fun open(start: Long) {
        phone.arrive()
        phone.arrive()
        assertEquals("seek $start", phone.calls.last())
    }

    private fun WordAudioPlayer.isHeard() {
        assertEquals(PlaybackState.PLAYING, state.value)
        phone.end()
        assertEquals(PlaybackState.IDLE, state.value)
        release()
    }

    private val opened get() = MediaPlayer.all.sumOf { player -> player.calls.count { it.startsWith("open") } }

    @Test
    fun aRepetitionOpensNothing() {
        val first = begin(FIRST)
        open(FIRST)
        first.isHeard()
        // Again, the next ayah, and one that the reader cuts short.
        for (start in listOf(FIRST, SECOND, THIRD)) {
            val clip = begin(start)
            phone.arrive()
            if (start < THIRD) clip.isHeard() else clip.release()
        }
        assertFalse(phone.isPlaying)
        begin(FIRST)
        assertEquals("seek $FIRST", phone.calls.last())
        assertEquals(1, opened)
    }

    /** The session passes over no ayah: what was not heard to its end starts over, and is said to fail after that. */
    @Test
    fun aKeptPlayerThatFailsOpensTheFileAnewOnce() {
        begin(FIRST).also { open(FIRST) }.isHeard()
        val clip = begin(SECOND)
        phone.arrive()
        phone.breakOff()
        assertEquals(PlaybackState.PLAYING, clip.state.value)
        assertEquals(2, opened)
        open(SECOND)
        phone.breakOff()
        assertEquals(PlaybackState.FAILED, clip.state.value)
        assertEquals(2, opened)
    }

    /** The session would otherwise show for minutes that it plays. */
    @Test
    fun aFileOpenedAnewThatDoesNotComeFails() {
        begin(FIRST).also { open(FIRST) }.isHeard()
        val clip = begin(SECOND)
        phone.arrive()
        phone.breakOff()
        Handler.all.last().runAll()
        assertEquals(PlaybackState.FAILED, clip.state.value)
    }

    /** To the next ayah, while the one before is fetched once more. */
    @Test
    fun aClipCutShortWhileItsFileOpensAnewLeavesNothingToSeekIn() {
        begin(FIRST).also { open(FIRST) }.isHeard()
        val clip = begin(SECOND)
        phone.arrive()
        phone.breakOff()
        clip.release()
        val next = begin(THIRD)
        open(THIRD)
        next.isHeard()
    }

    /** In the pause after an ayah the reader repeats it, and the player still reads ahead: nothing may sound then. */
    @Test
    fun aPlayerThatFailsWhileNothingSoundsOpensNothingUntilTheNextClip() {
        for (repetitions in 0..1) {
            MediaPlayer.all.clear()
            begin(FIRST).also { open(FIRST) }.isHeard()
            repeat(repetitions) { begin(FIRST).also { phone.arrive() }.isHeard() }
            phone.breakOff()
            assertEquals(1, opened)
            val clip = begin(FIRST)
            assertEquals(2, opened)
            open(FIRST)
            clip.isHeard()
            players.release()
        }
    }

    @Test
    fun aPlayerThatFailedWithoutAWordYetOpensTheFileAnew() {
        begin(FIRST).also { open(FIRST) }.isHeard()
        phone.fail()
        val clip = begin(SECOND)
        open(SECOND)
        clip.isHeard()
        assertEquals(2, opened)
    }

    @Test
    fun anotherFileIsOpened() {
        begin(FIRST).also { open(FIRST) }.isHeard()
        begin(FIRST, "https://host/other.mp3")
        assertEquals("open https://host/other.mp3", phone.calls.last { it.startsWith("open") })
    }

    @Test
    fun aPausedSessionHoldsNoPlayer() {
        begin(FIRST).also { open(FIRST) }.isHeard()
        players.pause()
        assertEquals("release", phone.calls.last())
        begin(FIRST).also { open(FIRST) }.isHeard()
        assertEquals(2, MediaPlayer.all.size)
    }

    private companion object {
        const val SURAH = "https://host/026.mp3"

        /** Where the ayahs begin. */
        const val FIRST = 5_000L
        const val SECOND = 6_000L
        const val THIRD = 7_000L
        const val LENGTH = 1_000L
    }
}
