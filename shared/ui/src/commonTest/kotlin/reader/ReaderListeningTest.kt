package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.mutableStateOf
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderListeningTest {
    private val state = mutableStateOf(ListeningState())

    private fun TestScope.session(): Pair<ReaderListening, ListeningController> {
        val controller = ListeningController(TestLibrary(), backgroundScope, createPlayer = { TestPlayer() }) { it }
        runCurrent()
        val pages = ReaderPages(FakeReaderMushafRepository(), Logger.withTag("test"))
        val listening = ReaderListening(controller, pages, state, mutableStateOf(false), mutableStateOf(false))
        listening.listen(AyahKey(2, 60))
        state.value = controller.state.value
        assertTrue(listening.locate(9, shown = true, follow = true))
        return listening to controller
    }

    @Test
    fun theVoiceThatReachesTheOpenPageIsFollowedAgain() =
        runTest {
            val (listening) = session()
            assertTrue(listening.locate(10, shown = false, follow = true))
            listening.onPageSettled { it == 11 }
            assertTrue(listening.away)
            assertFalse(listening.locate(10, shown = false, follow = true))
            assertTrue(listening.locate(11, shown = true, follow = true))
            assertFalse(listening.away)
            assertTrue(listening.locate(12, shown = false, follow = true))
        }

    @Test
    fun theVoiceThatLeavesTheTafsirPageDoesNotPullTheReaderLater() =
        runTest {
            val (listening) = session()
            assertFalse(listening.locate(10, shown = false, follow = false))
            assertTrue(listening.away)
            assertFalse(listening.locate(10, shown = false, follow = true))
        }

    @Test
    fun aPausedRecitationTurnsThePageOnlyForTheStepButtons() =
        runTest {
            val (listening, controller) = session()
            controller.pause()
            state.value = controller.state.value
            listening.step(forward = true)
            assertTrue(listening.locate(10, shown = false, follow = true))
            // The sleep timer ends the surah and goes back to its first ayah.
            assertFalse(listening.locate(2, shown = false, follow = true))
            assertTrue(listening.away)
        }
}
