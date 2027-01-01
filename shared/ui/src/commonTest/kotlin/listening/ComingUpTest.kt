package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** What a player may open ahead: only what is surely heard next, as its data is spent before it is heard. */
@OptIn(ExperimentalCoroutinesApi::class)
class ComingUpTest {
    private val library = TestLibrary().apply { host = "https://host/" }
    private val player = TestPlayer()
    private val clock = TestTimeSource()
    private val voice = Reciters.require(SURAH_RECITER)

    private fun TestScope.reciting(key: AyahKey): ListeningController {
        val controller = ListeningController(library, backgroundScope, clock, { player }) { it }
        runCurrent()
        controller.selectReciter(voice)
        controller.playFrom(key)
        runCurrent()
        return controller
    }

    /** Asked twice, as the player does: the first question only has the clip looked up. */
    private fun TestScope.comingUp(controller: ListeningController): RecitationClip? {
        controller.comingUp(LEFT)
        runCurrent()
        return controller.comingUp(LEFT)
    }

    @Test
    fun theNextSurahIsKnownBeforeTheLastAyahAndIsTheOneThenHeard() =
        runTest {
            val controller = reciting(AyahKey(1, 5))
            assertNull(controller.comingUp(LEFT))
            runCurrent()
            val asked = library.fetched.size
            val next = assertNotNull(controller.comingUp(LEFT))
            assertEquals("https://host/$SURAH_RECITER/2", next.source)
            // The question comes every second.
            runCurrent()
            assertEquals(asked, library.fetched.size)
            repeat(3) {
                player.end()
                runCurrent()
            }
            assertEquals(AyahKey(2, 1), controller.state.value.key)
            assertEquals(next, player.stretch)
        }

    @Test
    fun nothingComesUpWhereTheVoiceMayStopOrGoBack() =
        runTest {
            val controller = reciting(AyahKey(1, 7))
            assertNotNull(comingUp(controller))

            controller.setRepeat(ListeningRepeat(RepeatScope.PASSAGE, AyahKey(1, 6), AyahKey(1, 7), times = 2))
            assertNull(comingUp(controller), "a repeat")
            controller.setRepeat(null)
            assertNotNull(comingUp(controller))

            controller.setTimer(SleepTimer.END_SURAH)
            assertNull(comingUp(controller), "the end of the surah")
            controller.setTimer(SleepTimer.MINUTES_15)
            assertNotNull(comingUp(controller), "a timer that is not over by then")
            clock += 15.minutes - LEFT + 1.seconds
            assertNull(comingUp(controller), "a timer that is over before the end")
            controller.setTimer(SleepTimer.OFF)

            controller.playFrom(AyahKey(114, 6))
            runCurrent()
            assertNull(comingUp(controller), "the last surah")
            controller.playExcerpt(Excerpts.all.first())
            runCurrent()
            assertNull(comingUp(controller), "a selected recitation")
        }

    @Test
    fun onlyAFileOfASurahOnItsHostIsWorthOpeningAhead() =
        runTest {
            val controller = reciting(AyahKey(1, 7))
            library.host = "/downloads/"
            assertNull(comingUp(controller), "a downloaded surah")
            library.host = "https://host/"
            controller.selectReciter(Reciters.all.first { it.audio is RecitationAudio.PerAyah })
            runCurrent()
            val asked = library.fetched.size
            assertNull(comingUp(controller), "a voice with a file per ayah")
            assertEquals(asked, library.fetched.size)
        }

    @Test
    fun aDrawChosenOrDroppedInTheLastSecondsChangesWhatComesUp() =
        runTest {
            val controller = reciting(AyahKey(1, 7))
            controller.setShuffle(ListeningShuffle.SURAH)
            controller.selectSurah(1)
            controller.selectAyah(7)
            runCurrent()
            assertNotNull(comingUp(controller))
            controller.setShuffle(ListeningShuffle.OFF)
            assertEquals("https://host/$SURAH_RECITER/2", comingUp(controller)?.source)
            controller.setShuffle(ListeningShuffle.SURAH)
            controller.selectSurah(1)
            controller.selectAyah(7)
            runCurrent()
            val draw = assertNotNull(comingUp(controller))
            player.end()
            runCurrent()
            assertEquals(draw, player.stretch)
        }

    @Test
    fun aSurahThatCannotBeLookedUpIsLeftToItsTurn() =
        runTest {
            val controller = reciting(AyahKey(1, 7))
            library.unreachable = true
            assertNull(comingUp(controller))
            library.unreachable = false
            player.end()
            runCurrent()
            assertEquals("https://host/$SURAH_RECITER/2", player.path)
        }

    @Test
    fun anAyahThatHaltedIsLoadedAgainUnlessThePlayerWasPaused() =
        runTest {
            val controller = reciting(AyahKey(2, 3))
            val asked = library.fetched.size
            controller.pause()
            controller.startOver()
            runCurrent()
            assertEquals(asked, library.fetched.size)
            controller.play()
            controller.startOver()
            // A pause is then one of an ayah that loads.
            assertTrue(controller.state.value.loading)
            runCurrent()
            assertEquals(AyahKey(2, 3), controller.state.value.key)
            assertTrue(library.fetched.size > asked)
        }

    private companion object {
        val LEFT = 10.seconds
    }
}
