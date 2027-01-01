package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.radio.RadioProgram
import com.haithamassoli.aywabayan.core.radio.RadioPrograms
import com.haithamassoli.aywabayan.core.radio.RadioSection
import com.haithamassoli.aywabayan.data.radio.RadioLibrary
import com.haithamassoli.aywabayan.data.radio.RadioPreferences
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.PlaybackTurn
import com.haithamassoli.aywabayan.ui.listening.SleepTimer
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class RadioControllerTest {
    private val library = FakeRadioLibrary()
    private val player = FakeRadioPlayer()
    private val turn = PlaybackTurn()

    private fun TestScope.controller() =
        RadioController(library, turn, backgroundScope, testTimeSource) { player }.also { runCurrent() }

    private val RadioController.now get() = state.value

    /** On the way the connection is gone: nobody takes the phone out of the pocket for it. */
    @Test
    fun aStationThatIsLostIsAskedForAgainForHalfAMinute() =
        runTest {
            val radio = controller()
            radio.play()
            player.events.heard()
            advanceTimeBy(5.minutes)

            player.events.ended()
            assertTrue(radio.now.playing && radio.now.loading)
            advanceTimeBy(1.1.seconds)
            assertEquals(2, player.opened.size)
            player.events.heard()
            assertTrue(radio.now.heard)

            // This time it stays away, and comes back for a moment only.
            advanceTimeBy(5.minutes)
            repeat(10) {
                if (!radio.now.playing) return@repeat
                player.events.failed(RadioFailure.CONNECTION)
                advanceTimeBy(8.1.seconds)
                if (it == 1) player.events.heard()
            }
            assertEquals(RadioFailure.CONNECTION, radio.now.failure)
            assertFalse(radio.now.playing)
            assertEquals("stop", player.last)
            val tries = player.opened.size
            advanceTimeBy(5.minutes)
            assertEquals(tries, player.opened.size)
        }

    /** A pause closes the connection of a station; a recording waits with what has arrived of it. */
    @Test
    fun aPauseSpendsNothingOnAStationAndKeepsThePlaceOfARecording() =
        runTest {
            val radio = controller()
            radio.play()
            player.events.heard()
            radio.pause()
            assertEquals("release", player.last)
            radio.play()
            assertEquals(2, player.opened.size)

            val recording = RadioPrograms.of(RadioSection.TABARI).first()
            radio.play(recording)
            player.events.heard()
            player.place = 90.seconds
            radio.pause()
            assertEquals("hold", player.last)
            radio.play()
            assertEquals("resume", player.last)
            // Another voice had the player meanwhile: the recording is opened again at its place.
            radio.giveWay()
            player.place = Duration.ZERO
            radio.play()
            assertEquals(recording to 90.seconds, player.opened.last())
        }

    @Test
    fun whatWasAskedForBeforeSaysNothingOfWhatIsHeard() =
        runTest {
            val radio = controller()
            radio.play()
            val before = player.events
            radio.next()
            before.failed(RadioFailure.UNAVAILABLE)
            before.title("Sudais - Al-Baqarah")
            assertNull(radio.now.failure)
            assertNull(radio.now.now)
            player.events.title("Sudais - Al-Baqarah")
            assertEquals("سورة البقرة", radio.now.now)
        }

    @Test
    fun theRecitationAndTheRadioTakeTurns() =
        runTest {
            val recitation =
                ListeningController(TestLibrary(), backgroundScope, createPlayer = { TestPlayer() }, turn = turn) { it }
            val radio = controller()
            recitation.playFrom(AyahKey(2, 5))
            runCurrent()
            radio.play()
            assertFalse(recitation.state.value.playing)
            assertTrue(radio.now.playing)

            recitation.play()
            runCurrent()
            assertFalse(radio.now.playing)
            assertEquals("stop", player.last)
            assertEquals(AyahKey(2, 5), recitation.state.value.key)
            assertTrue(recitation.state.value.playing)
        }

    /** What nobody can see is not fetched, and goes on from its place. */
    @Test
    fun aVideoStopsOutOfSightAndAStationDoesNot() =
        runTest {
            val radio = controller()
            radio.play()
            player.events.heard()
            radio.leavePicture()
            assertTrue(radio.now.playing)

            val video = RadioPrograms.of(RadioSection.VIDEOS).first()
            radio.play(video)
            player.events.heard()
            player.place = 12.seconds
            radio.pause()
            assertTrue(radio.now.pictured)
            radio.leavePicture()
            assertEquals("stop", player.last)
            assertFalse(radio.now.pictured)
            player.place = Duration.ZERO
            radio.play()
            assertEquals(video to 12.seconds, player.opened.last())
        }

    /** It goes on loading while it is held, and may break off or be sought to its end there. */
    @Test
    fun whatIsPausedStaysSilentWhateverBecomesOfIt() =
        runTest {
            val part = RadioPrograms.of(RadioSection.TABARI).first()
            val radio = controller()
            radio.play(part)
            player.events.heard()
            player.place = 12.seconds
            radio.pause()
            player.events.failed(RadioFailure.CONNECTION)
            advanceTimeBy(1.minutes)
            assertEquals("release", player.last)
            assertNull(radio.now.failure)
            player.place = Duration.ZERO
            radio.play()
            assertEquals(part to 12.seconds, player.opened.last())

            player.events.heard()
            radio.pause()
            player.events.ended()
            assertEquals("release", player.last)
            assertFalse(radio.now.playing)
        }

    @Test
    fun aPartOfTheTafsirGoesOnIntoTheNext() =
        runTest {
            val parts = RadioPrograms.of(RadioSection.TABARI)
            val radio = controller()
            radio.play(parts.first())
            player.events.heard()
            player.events.ended()
            assertEquals(parts[1] to Duration.ZERO, player.opened.last())
            assertTrue(radio.now.playing)
        }

    @Test
    fun theTimerStopsAlsoWhatWasChosenAfterIt() =
        runTest {
            val radio = controller()
            radio.play()
            player.events.heard()
            radio.setTimer(SleepTimer.MINUTES_15)
            advanceTimeBy(10.minutes)
            radio.next()
            player.events.heard()
            assertEquals(5, radio.remainingMinutes())
            advanceTimeBy(5.1.minutes)
            assertFalse(radio.now.playing)
            assertEquals(SleepTimer.OFF, radio.now.timer)
        }

    /** A call has paused it when the time is up: the player must forget to go on after the call. */
    @Test
    fun theTimerAlsoEndsWhatTheSystemPaused() =
        runTest {
            val radio = controller()
            radio.play(RadioPrograms.of(RadioSection.TABARI).first())
            player.events.heard()
            radio.setTimer(SleepTimer.MINUTES_15)
            radio.pause()
            player.last = ""
            advanceTimeBy(15.1.minutes)
            assertEquals("hold", player.last)

            radio.play(RadioPrograms.first)
            player.events.heard()
            radio.setTimer(SleepTimer.MINUTES_15)
            radio.pause()
            player.last = ""
            advanceTimeBy(15.1.minutes)
            assertEquals("release", player.last)
        }

    /** A connection that brings too little to play never says that it failed. */
    @Test
    fun whatNeverSoundsIsGivenUp() =
        runTest {
            val radio = controller()
            radio.play()
            advanceTimeBy(20.seconds)
            player.events.waiting()
            assertTrue(radio.now.loading)
            advanceTimeBy(10.1.seconds)
            assertEquals(RadioFailure.CONNECTION, radio.now.failure)

            radio.play()
            player.events.heard()
            advanceTimeBy(5.minutes)
            assertTrue(radio.now.heard)
            player.events.waiting()
            radio.pause()
            advanceTimeBy(1.minutes)
            assertNull(radio.now.failure)
        }

    /** Only what was really heard is offered next time, and never a picture, which needs the player. */
    @Test
    fun theLastOneHeardIsOfferedNextTime() =
        runTest {
            val station = RadioPrograms.of(RadioSection.RECITERS)[3]
            library.saved.value = RadioPreferences(last = "saudi", favorites = setOf("of-a-newer-version"))
            val radio = controller()
            radio.play(station)
            player.events.failed(RadioFailure.UNAVAILABLE)
            runCurrent()
            assertEquals("saudi", library.saved.value.last)
            radio.play()
            player.events.heard()
            runCurrent()
            assertEquals(station.id, library.saved.value.last)
            radio.play(RadioPrograms.of(RadioSection.CHANNELS).first())
            player.events.heard()
            radio.toggleFavorite(station)
            runCurrent()
            assertEquals(RadioPreferences(station.id, setOf("of-a-newer-version", station.id)), library.saved.value)
            assertEquals(station, controller().now.program)
        }
}

private class FakeRadioLibrary : RadioLibrary {
    override val saved = MutableStateFlow(RadioPreferences())

    override suspend fun update(change: (RadioPreferences) -> RadioPreferences) = saved.update(change)

    override suspend fun securely(url: String) = url
}

private class FakeRadioPlayer : RadioPlayer {
    val opened = mutableListOf<Pair<RadioProgram, Duration>>()
    lateinit var events: RadioEvents

    /** The last thing asked of it. */
    var last = ""
    override var place = Duration.ZERO
    override val length: Duration? = null

    override fun play(
        program: RadioProgram,
        from: Duration,
        events: RadioEvents,
    ) {
        opened += program to from
        this.events = events
        last = "play"
    }

    override fun hold() {
        last = "hold"
    }

    override fun resume() {
        last = "resume"
    }

    override fun release() {
        last = "release"
    }

    override fun stop() {
        last = "stop"
    }

    override fun seekTo(place: Duration) = Unit

    override fun describe(line: String) = Unit

    @Composable
    override fun Picture(modifier: Modifier) = Unit
}
