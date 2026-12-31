package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ArrivingAudio
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the listener hears, and what is fetched, while an ayah with a file of its own is still arriving. */
@OptIn(ExperimentalCoroutinesApi::class)
class ArrivingAyahTest {
    private val library = TestLibrary()
    private val player = TestPlayer()

    private fun TestScope.controller() =
        ListeningController(library, backgroundScope, createPlayer = { player }) { it }.also { runCurrent() }

    /** A slow connection and a player that can begin with what is arriving. */
    private fun arriving() =
        ArrivingAudio(ARRIVING).also {
            library.arriving = it
            player.playsArriving = true
        }

    @Test
    fun anAyahIsHeardWhileItArrivesAndTheNextOneIsFetchedAfterIt() =
        runTest {
            val audio = arriving()
            val controller = controller()
            controller.playFrom(AyahKey(2, 282))
            runCurrent()
            assertEquals(audio, player.stretch?.arriving)
            assertFalse(controller.state.value.loading)
            assertTrue(audio.isHeard)
            // The next one would take the bandwidth of the one being heard, also when a repeat changes what is next.
            controller.setRepeat(ListeningRepeat(RepeatScope.AYAH, AyahKey(2, 282), AyahKey(2, 282), times = 2))
            controller.setRepeat(null)
            runCurrent()
            assertEquals(listOf("husary/2:282"), library.fetched)

            audio.put(0, ByteArray(ARRIVING), ARRIVING)
            library.arrival.complete(Unit)
            runCurrent()
            assertEquals(listOf("husary/2:282", "husary/2:283"), library.fetched)
            // It goes on in the same sound: the file it is in now is not started over.
            assertEquals(1, player.speeds.size)
        }

    @Test
    fun anAyahRepeatedAfterItArrivedIsNotFetchedAgain() =
        runTest {
            arriving()
            val controller = controller()
            controller.playFrom(AyahKey(2, 282))
            runCurrent()
            controller.setRepeat(ListeningRepeat(RepeatScope.AYAH, AyahKey(2, 282), AyahKey(2, 282), times = 2))
            library.arrival.complete(Unit)
            runCurrent()
            player.end()
            runCurrent()
            assertEquals(1, player.returns)
            assertEquals(1, player.speeds.size)
        }

    @Test
    fun aPlayerThatNeedsTheWholeFileWaitsForIt() =
        runTest {
            arriving()
            player.playsArriving = false
            val controller = controller()
            controller.playFrom(AyahKey(2, 282))
            runCurrent()
            assertTrue(controller.state.value.loading)
            assertEquals(null, player.stretch)
            // The library does not wait for a lost connection as long as for a listener.
            assertFalse(library.isHeard)
            library.arrival.complete(Unit)
            runCurrent()
            assertEquals(RecitationClip("husary/2:282"), player.stretch)
        }

    @Test
    fun aPlayerThatCannotBeginWithWhatArrivesPlaysTheFile() =
        runTest {
            val audio = arriving()
            player.starts = false
            val controller = controller()
            controller.playFrom(AyahKey(2, 282))
            runCurrent()
            player.error(null)
            runCurrent()
            // The fetch waits for a lost connection only as long as in silence.
            assertFalse(audio.isHeard)
            assertTrue(controller.state.value.loading)
            assertEquals(null, controller.state.value.failure)
            player.starts = true
            library.arrival.complete(Unit)
            runCurrent()
            assertEquals(RecitationClip("husary/2:282"), player.stretch)
            assertFalse(controller.state.value.loading)
            assertTrue(controller.state.value.playing)
        }

    @Test
    fun aPlayerThatNeverSaysWhetherItBeganGetsTheFile() =
        runTest {
            arriving()
            player.starts = false
            val controller = controller()
            controller.playFrom(AyahKey(2, 282))
            runCurrent()
            player.starts = true
            library.arrival.complete(Unit)
            runCurrent()
            assertEquals(RecitationClip("husary/2:282"), player.stretch)
            assertFalse(controller.state.value.loading)
        }

    @Test
    fun anAyahLeftWhileItArrivesIsNotHeardOfAgain() =
        runTest {
            val ways =
                listOf<ListeningController.() -> Unit>(
                    { nextAyah() },
                    { selectReciter(Reciters.require("alafasy")) },
                    { close() },
                    // Before it is heard, a pause is a stop.
                    { pause() },
                )
            for ((way, leave) in ways.withIndex()) {
                arriving()
                library.arrival = CompletableDeferred()
                player.starts = false
                val controller = controller()
                controller.playFrom(AyahKey(2, 282))
                runCurrent()
                val fetched = library.fetched.size
                val (end, error) = player.end to player.error
                controller.leave()
                runCurrent()
                val state = controller.state.value
                val begun = player.speeds.size
                end()
                error(null)
                runCurrent()
                assertEquals(state, controller.state.value, "way $way")
                assertEquals(begun, player.speeds.size, "way $way")
                // Its file, should it still come, starts nothing where the voice is to be silent.
                library.arrival.complete(Unit)
                runCurrent()
                assertEquals(state.playing, controller.state.value.playing, "way $way")
                if (!state.playing) assertEquals(fetched, library.fetched.size, "way $way")
                if (!state.playing) assertEquals(begun, player.speeds.size, "way $way")
                controller.close()
            }
        }

    @Test
    fun anAyahPausedWhileItArrivesGoesOnFromThere() =
        runTest {
            val audio = arriving()
            val controller = controller()
            controller.playFrom(AyahKey(2, 282))
            runCurrent()
            controller.pause()
            audio.put(0, ByteArray(ARRIVING), ARRIVING)
            library.arrival.complete(Unit)
            runCurrent()
            assertFalse(controller.state.value.playing)
            controller.play()
            runCurrent()
            assertEquals(1, player.resumes)
            assertEquals(1, player.speeds.size)
            assertEquals(listOf("husary/2:282", "husary/2:283"), library.fetched)
        }

    @Test
    fun aConnectionLostWhileAnAyahArrivesIsWhatTheReaderIsTold() =
        runTest {
            val audio = arriving()
            val controller = controller()
            controller.playFrom(AyahKey(2, 282))
            runCurrent()
            library.arrival.completeExceptionally(IllegalStateException("Disconnected"))
            runCurrent()
            // What arrived is still heard.
            assertTrue(controller.state.value.playing)
            audio.fail()
            player.error(null)
            runCurrent()
            assertEquals(PlaybackFailure.CONNECTION, controller.state.value.failure)
            assertFalse(controller.state.value.playing)

            // Lost before anything was heard, it ends the same way.
            library.arrival = CompletableDeferred()
            player.starts = false
            controller.play()
            runCurrent()
            library.arrival.completeExceptionally(IllegalStateException("Disconnected"))
            player.error(null)
            runCurrent()
            assertEquals(PlaybackFailure.CONNECTION, controller.state.value.failure)
            assertFalse(controller.state.value.loading)
        }

    private companion object {
        /** The bytes of the ayah. */
        const val ARRIVING = 1_000
    }
}
