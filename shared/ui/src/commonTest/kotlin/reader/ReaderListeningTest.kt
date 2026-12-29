package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
            listening.onPageSettled(inText = false) { it == 11 }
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

    /** In the text mushaf the ayah is what is followed: its page may be longer than the screen. */
    @Test
    fun aReaderWhoScrollsTheAyahOutOfSightIsNotPulledBack() =
        runTest {
            val (listening) = session()
            listening.onTextRests(inSight = false)
            assertTrue(listening.away)
            assertFalse(listening.locate(9, shown = false, follow = true))
            // Its bar leads back, and the text goes to the ayah even though its page is already open.
            var led: Pair<Int, AyahKey>? = null
            listening.returnToAyah { page, ayah -> led = page to ayah }
            assertEquals(9 to AyahKey(2, 60), led)
            assertFalse(listening.away)
            assertEquals(AyahKey(2, 60), listening.shown?.ayah)
        }

    @Test
    fun turningBackToThePageOfTheTextIsNotYetMeetingTheAyah() =
        runTest {
            val (listening) = session()
            listening.onTextRests(inSight = false)
            listening.onPageSettled(inText = true) { false }
            listening.onPageSettled(inText = true) { true }
            assertTrue(listening.away, "the page opens where it was left, past the ayah")
            listening.onTextRests(inSight = true)
            assertFalse(listening.away)
        }

    @Test
    fun aPageTheRecitationTurnedToIsFollowedBeforeItsAyahIsInSight() =
        runTest {
            val (listening) = session()
            assertTrue(listening.locate(10, shown = false, follow = true))
            listening.onPageSettled(inText = true) { true }
            assertFalse(listening.away)
        }

    @Test
    fun aRequestTakenBackIsNotShownOnceItsRowIsThere() =
        runTest {
            val (listening) = session()
            val row = CompletableDeferred<Unit>()
            val scrolledTo = mutableListOf<AyahKey>()
            backgroundScope.launch {
                listening.showEachAsked { ayah ->
                    row.await()
                    scrolledTo += ayah
                    true
                }
            }

            fun ask(request: ShownAyah?) {
                listening.shown = request
                Snapshot.sendApplyNotifications()
                runCurrent()
            }
            ask(ShownAyah(AyahKey(2, 61)))
            // The reader turns away while the page of the ayah is still being read.
            listening.onPageSettled(inText = true) { false }
            ask(listening.shown)
            row.complete(Unit)
            runCurrent()
            assertEquals(emptyList(), scrolledTo)
            ask(ShownAyah(AyahKey(2, 62)))
            assertEquals(listOf(AyahKey(2, 62)), scrolledTo)
            assertNull(listening.shown)
        }

    @Test
    fun theTextOnItsWayToTheAyahIsNotTheReaderTurningAway() =
        runTest {
            val (listening) = session()
            listening.shown = ShownAyah(AyahKey(2, 61))
            val request = assertNotNull(listening.shown)
            // It stands still for a moment before it moves: the page is still being read, or an earlier scroll gave
            // way.
            listening.onTextRests(inSight = false)
            assertFalse(listening.away)
            listening.onShown(request, inSight = true)
            listening.onTextRests(inSight = false)
            assertTrue(listening.away)
        }

    @Test
    fun aRequestTheReaderTurnedAwayFromIsDropped() =
        runTest {
            val (listening) = session()
            listening.shown = ShownAyah(AyahKey(2, 61))
            listening.onPageSettled(inText = true) { false }
            assertNull(listening.shown)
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
