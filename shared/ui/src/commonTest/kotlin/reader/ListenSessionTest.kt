package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.SURAH_RECITER
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.study.panel.PlaybackState
import com.haithamassoli.aywabayan.ui.testing.FakeWordAudioPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class ListenSessionTest {
    private val options = ListenOptions(Passage(2, 1, 2), each = 2, rounds = 2, gap = 2)

    private val library = TestLibrary()

    @Test
    fun everyReaderHasItsOwnName() {
        assertEquals(
            Reciters.all.size,
            Reciters.all
                .map { reciterName(it.id) }
                .distinct()
                .size,
        )
    }

    @Test
    fun repeatsAndWaitsThroughTheLastGapBeforeOfferingTheMicrophone() =
        runTest {
            val session = ListenSession(options)
            val clips = mutableListOf<FakeWordAudioPlayer>()
            launch {
                session.play({ FakeWordAudioPlayer().also(clips::add) }, library::stream)
            }
            runCurrent()
            assertTrue(session.waiting)
            advanceTimeBy(15999)
            assertTrue(session.waiting)
            assertEquals(2, session.step?.round)
            advanceTimeBy(1)
            runCurrent()
            assertFalse(session.waiting)
            assertNull(session.step)
            assertTrue(clips.all { it.released })
            val expected = listOf(1, 1, 2, 2, 1, 1, 2, 2).map { "${options.reciter}/2:$it" }
            assertEquals(expected, clips.flatMap { it.toggled })
        }

    @Test
    fun cancellationReleasesThePlayingClipAndPreservesPosition() =
        runTest {
            val session = ListenSession(options)
            val clip = FakeWordAudioPlayer()
            clip.state.value = PlaybackState.LOADING
            val active = launch { session.play({ clip }, library::stream) }
            runCurrent()
            assertTrue(session.loading)
            clip.state.value = PlaybackState.PLAYING
            runCurrent()
            assertFalse(session.loading)
            active.cancelAndJoin()
            assertTrue(clip.released)
            assertFalse(session.waiting)
            assertEquals(1, session.step?.repetition)
        }

    @Test
    fun failuresAndTimeoutsCanRetryWithoutSkippingTheAyah() =
        runTest {
            for (state in listOf(PlaybackState.FAILED, PlaybackState.LOADING, PlaybackState.PLAYING)) {
                val session = ListenSession(options)
                val clip = FakeWordAudioPlayer()
                clip.state.value = state
                session.play({ clip }, library::stream)
                assertTrue(session.failed && session.paused)
                assertTrue(clip.released)
                assertEquals(1, session.step?.repetition)
                session.paused = false
                session.play(::FakeWordAudioPlayer, library::stream)
                assertNull(session.step)
                assertFalse(session.failed)
            }
        }

    @Test
    fun goingOnFromAFailurePlaysTheNextAyahButKeepsAPauseOfTheReader() =
        runTest {
            val session = ListenSession(options)
            session.play(::FakeWordAudioPlayer) { _, _ -> error("Offline") }
            session.turn(forward = true)
            assertFalse(session.failed || session.paused)
            session.paused = true
            session.turn(forward = true)
            assertTrue(session.paused)
        }

    /** The ring is drawn for as long as it steps, and it steps no more once paused: only a state it read empties it. */
    @Test
    fun aPauseTellsWhoeverReadHowMuchWasHeardThatItIsNothing() =
        runTest {
            val session = ListenSession(options)
            val clip = FakeWordAudioPlayer().apply { state.value = PlaybackState.PLAYING }
            backgroundScope.launch { session.play({ clip }, library::stream) }
            runCurrent()
            clip.progress = 0.4f
            val shown = mutableListOf<Float>()
            backgroundScope.launch { snapshotFlow { session.progress }.toList(shown) }
            runCurrent()
            session.paused = true
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertEquals(listOf(0.4f, 0f), shown)
        }

    /** The «استمع» shortcut and the buttons of the headphones start the recitation of the reader at any time. */
    @Test
    fun theRecitationOfTheReaderNeverSoundsWithIt() =
        runTest {
            val recitation =
                ListeningController(TestLibrary(), backgroundScope, TestTimeSource(), { TestPlayer() }) { it }
            runCurrent()
            recitation.playFrom(AyahKey(2, 1))
            runCurrent()
            val session = ListenSession(options)
            val sound = TestSound()
            val clip = FakeWordAudioPlayer().apply { state.value = PlaybackState.PLAYING }
            val playing = launch { session.playAlone(recitation, sound, { clip }, library::stream) }
            runCurrent()
            assertFalse(recitation.state.value.playing || session.paused)
            recitation.play()
            runCurrent()
            assertTrue(session.paused)
            playing.cancelAndJoin()
            assertNull(sound.lost)
        }

    @Test
    fun anInterruptionPausesAlsoInTheTurnOfTheReader() =
        runTest {
            val recitation =
                ListeningController(TestLibrary(), backgroundScope, TestTimeSource(), { TestPlayer() }) { it }
            val session = ListenSession(options)
            val sound = TestSound()
            launch { session.playAlone(recitation, sound, ::FakeWordAudioPlayer, library::stream) }
            runCurrent()
            assertTrue(session.waiting)
            sound.lost?.invoke()
            assertTrue(session.paused)
        }

    private class TestSound : SoundHold {
        var lost: (() -> Unit)? = null

        override fun take(lost: () -> Unit): Boolean {
            this.lost = lost
            return true
        }

        override fun release() {
            lost = null
        }
    }

    @Test
    fun aReciterWithAFilePerSurahPlaysEachAyahAsItsStretch() =
        runTest {
            val session = ListenSession(options.copy(reciter = SURAH_RECITER, each = 1, rounds = 1, gap = 0))
            val clips = mutableListOf<FakeWordAudioPlayer>()
            session.play({ FakeWordAudioPlayer().also(clips::add) }, library::stream)
            assertNull(session.step)
            assertEquals(listOf(1_000L to 2_000L, 2_000L to 3_000L), clips.flatMap { it.stretches })
        }

    @Test
    fun anAyahThatCannotBeFoundStopsWithoutSkippingIt() =
        runTest {
            val session = ListenSession(options)
            session.play(::FakeWordAudioPlayer) { _, _ -> error("Offline") }
            assertTrue(session.failed && session.paused)
            assertFalse(session.loading)
            assertEquals(1, session.step?.repetition)
        }

    @Test
    fun goingToAnotherAyahCutsTheOneThatPlaysShort() =
        runTest {
            val session = ListenSession(options)
            val clips = mutableListOf<FakeWordAudioPlayer>()
            launch {
                session.play(
                    { FakeWordAudioPlayer().also(clips::add).apply { state.value = PlaybackState.PLAYING } },
                    library::stream,
                )
            }

            fun turn(forward: Boolean): String? {
                session.turn(forward)
                runCurrent()
                assertTrue(clips.dropLast(1).all { it.released })
                return session.step?.run { "$ayah, $repetition, $round" }
            }
            runCurrent()
            assertEquals("2, 1, 1", turn(forward = true))
            // The passage once more, as it would come by itself.
            assertEquals("1, 1, 2", turn(forward = true))
            assertEquals("2, 1, 1", turn(forward = false))
            assertEquals("1, 1, 1", turn(forward = false))
            assertEquals("1, 1, 1", turn(forward = false))
            assertEquals(listOf(1, 2, 1, 2, 1, 1).map { "${options.reciter}/2:$it" }, clips.flatMap { it.toggled })
            repeat(4) { turn(forward = true) }
            assertNull(session.step)
            assertTrue(clips.all { it.released })
        }
}
