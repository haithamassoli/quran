package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.ui.listening.SURAH_RECITER
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.study.panel.PlaybackState
import com.haithamassoli.aywabayan.ui.testing.FakeWordAudioPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
