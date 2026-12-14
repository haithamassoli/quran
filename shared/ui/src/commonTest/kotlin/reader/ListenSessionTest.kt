package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.practice.recitationUrl
import com.haithamassoli.aywabayan.core.practice.reciterIds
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

    @Test
    fun everyReaderHasAnArabicLabel() {
        assertEquals(reciterIds().size, reciterIds().map(::reciterLabel).distinct().size)
    }

    @Test
    fun thePromptOmitsTheAnswersEvenFromAccessibilityText() {
        val text = "أ ب ج د"
        assertEquals(text, listeningPrompt(text, 1.0))
        assertEquals("أ ب ـــ ـــ", listeningPrompt(text, 0.5))
        assertEquals("ـــ ـــ ـــ ـــ", listeningPrompt(text, 0.0))
    }

    @Test
    fun repeatsAndWaitsThroughTheLastGapBeforeOfferingTheMicrophone() =
        runTest {
            val session = ListenSession(options)
            val clips = mutableListOf<FakeWordAudioPlayer>()
            launch {
                session.play { FakeWordAudioPlayer().also(clips::add) }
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
            val expected = listOf(1, 1, 2, 2, 1, 1, 2, 2).map { recitationUrl(options.reciter, 2, it) }
            assertEquals(expected, clips.flatMap { it.toggled })
        }

    @Test
    fun cancellationReleasesThePlayingClipAndPreservesPosition() =
        runTest {
            val session = ListenSession(options)
            val clip = FakeWordAudioPlayer()
            clip.state.value = PlaybackState.LOADING
            val active = launch { session.play { clip } }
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
                session.play { clip }
                assertTrue(session.failed && session.paused)
                assertTrue(clip.released)
                assertEquals(1, session.step?.repetition)
                session.paused = false
                session.play(::FakeWordAudioPlayer)
                assertNull(session.step)
                assertFalse(session.failed)
            }
        }
}
