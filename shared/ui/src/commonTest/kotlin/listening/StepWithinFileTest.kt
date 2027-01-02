package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ArrivingAudio
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Another ayah of a surah file that is open: what was fetched of the file is not fetched again. */
@OptIn(ExperimentalCoroutinesApi::class)
class StepWithinFileTest {
    private val library = TestLibrary()
    private val player = TestPlayer()

    /** Files given to the player. */
    private val files get() = player.speeds.size
    private val ListeningController.now get() = state.value

    private val otherVoice = Reciters.all.filter { it.audio is RecitationAudio.PerSurah && it.recites(3) }[1]

    /** The second surah, heard from its first ayah in a voice with a file per surah. */
    private fun TestScope.controller() =
        ListeningController(library, backgroundScope, createPlayer = { player }) { it }.also {
            runCurrent()
            it.choose(Reciters.require(SURAH_RECITER), 2)
            runCurrent()
            assertEquals(1, files)
        }

    @Test
    fun theNextThePreviousAndAChosenAyahAreHeardInTheOpenFile() =
        runTest {
            val controller = controller()
            controller.nextAyah()
            runCurrent()
            assertEquals(AyahKey(2, 2), controller.now.key)
            controller.seek(255)
            runCurrent()
            assertEquals(255_000, player.stretch?.start)
            controller.previousAyah()
            runCurrent()
            controller.pause()
            controller.listenFrom(7)
            runCurrent()
            assertEquals(7_000, player.stretch?.start)
            assertTrue(controller.now.heard)
            assertEquals(4, player.returns)
            assertEquals(1, files)
            // And from there on as before.
            player.end()
            runCurrent()
            assertEquals(AyahKey(2, 8), controller.now.key)
            assertEquals(1, player.continued)
        }

    @Test
    fun theLastOfSeveralQuickStepsIsHeard() =
        runTest {
            val controller = controller()
            player.starts = false
            val end = player.end
            repeat(3) { controller.nextAyah() }
            // The ayah left behind ends before the place of the new one is known.
            end()
            runCurrent()
            controller.nextAyah()
            // The voice reached the ayah before.
            player.started()
            assertTrue(controller.now.loading)
            runCurrent()
            assertEquals(AyahKey(2, 5), controller.now.key)
            assertEquals(5_000, player.stretch?.start)
            assertTrue(controller.now.loading)
            player.started()
            assertFalse(controller.now.loading)
            assertEquals(1, files)
        }

    @Test
    fun aStepThatFailsOpensTheFileAnewOnce() =
        runTest {
            val controller = controller()
            player.starts = false
            controller.seek(100)
            runCurrent()
            player.error(null)
            runCurrent()
            assertEquals(2, files)
            assertEquals(100_000, player.stretch?.start)
            assertEquals(null, controller.now.failure)
            assertTrue(controller.now.loading)
            player.error(null)
            runCurrent()
            assertEquals(2, files)
            assertEquals(PlaybackFailure.PLAYBACK, controller.now.failure)
        }

    @Test
    fun aVoiceThatBreaksOffAfterAStepIsAFailureAsEver() =
        runTest {
            val controller = controller()
            controller.seek(100)
            runCurrent()
            player.error(null)
            runCurrent()
            assertEquals(1, files)
            assertEquals(PlaybackFailure.PLAYBACK, controller.now.failure)
            controller.play()
            runCurrent()
            assertEquals(2, files)
        }

    @Test
    fun aFileThatAnswersNoMoreIsOpenedAnew() =
        runTest {
            val controller = controller()
            controller.seek(100)
            runCurrent()
            controller.startOver()
            runCurrent()
            assertEquals(2, files)
            assertEquals(100_000, player.stretch?.start)
        }

    @Test
    fun anotherSurahAnotherVoiceAndADownloadedFileAreLoaded() =
        runTest {
            val controller = controller()
            controller.nextSurah()
            runCurrent()
            assertEquals(2, files)
            controller.selectReciter(otherVoice)
            runCurrent()
            assertEquals(3, files)
            // Downloaded while it was heard.
            library.host = "/files/"
            controller.nextAyah()
            runCurrent()
            assertEquals(4, files)
            assertEquals("/files/${otherVoice.id}/3", player.path)
            assertEquals(0, player.returns)
        }

    /** Its timings may have to be fetched first. */
    @Test
    fun theVoiceIsSilentWhileAnotherSurahOrVoiceIsLookedUp() =
        runTest {
            val controller = controller()
            library.arriving = ArrivingAudio(length = 1)
            controller.nextSurah()
            runCurrent()
            assertEquals(2, player.prepared)
            library.arrival.complete(Unit)
            runCurrent()
            library.arrival = CompletableDeferred()
            controller.selectReciter(otherVoice)
            runCurrent()
            assertEquals(3, player.prepared)
        }

    @Test
    fun backFromASurahThatWasNotHeardYetIsLoaded() =
        runTest {
            val controller = controller()
            player.starts = false
            controller.nextSurah()
            runCurrent()
            controller.previousSurah()
            runCurrent()
            controller.nextAyah()
            runCurrent()
            assertEquals("$SURAH_RECITER/2", player.path)
            assertEquals(0, player.returns)
            assertEquals(4, files)
        }

    @Test
    fun aStepBeforeTheRepeatedPassageEndsTheRepeatInTheOpenFile() =
        runTest {
            val controller = controller()
            controller.setRepeat(ListeningRepeat(RepeatScope.PASSAGE, AyahKey(2, 10), AyahKey(2, 11), times = 2))
            runCurrent()
            assertEquals(AyahKey(2, 10), controller.now.key)
            assertEquals(1, player.returns)
            controller.seek(3)
            runCurrent()
            assertEquals(null, controller.now.repeat)
            assertEquals(2, player.returns)
            assertEquals(1, files)
        }

    @Test
    fun aTimerEndsTheAyahSteppedTo() =
        runTest {
            val controller = controller()
            controller.seek(286)
            runCurrent()
            controller.setTimer(SleepTimer.END_SURAH)
            player.end()
            runCurrent()
            assertFalse(controller.now.playing)
            assertEquals(1, files)
        }

    @Test
    fun aStepInAPauseWaitsInTheOpenFile() =
        runTest {
            val controller = controller()
            controller.pause()
            controller.nextAyah()
            controller.nextAyah()
            runCurrent()
            assertEquals(AyahKey(2, 3), controller.now.key)
            assertFalse(controller.now.playing)
            assertEquals(3_000, player.waiting?.start)
            assertEquals(0, player.returns)
            controller.play()
            runCurrent()
            assertTrue(controller.now.heard)
            assertEquals(3_000, player.stretch?.start)
            assertEquals(0, player.resumes)
            assertEquals(1, files)
        }

    @Test
    fun aStepInAPauseLetsGoOfAFileThatIsOnTheDeviceByNow() =
        runTest {
            val controller = controller()
            controller.pause()
            controller.nextAyah()
            runCurrent()
            library.host = "/files/"
            controller.nextAyah()
            runCurrent()
            assertEquals(null, player.waiting)
            controller.play()
            runCurrent()
            assertEquals("/files/$SURAH_RECITER/2", player.path)
            assertEquals(2, files)
        }
}
