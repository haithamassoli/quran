package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The voice goes on while a finger is on the pages. The ayahs 60 to 69 are on page 9 here, the next ten on page 10. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecitationFollowTest {
    private val state = mutableStateOf(ListeningState(active = true, key = AyahKey(2, 69), playing = true))
    private var pages = TouchedPages(open = 8)
    private var following: Job? = null
    private lateinit var controller: ListeningController

    private fun TestScope.following(
        follows: Boolean = true,
        inText: Boolean = true,
    ): ReaderListening {
        controller = ListeningController(TestLibrary(), backgroundScope, createPlayer = { TestPlayer() }) { it }
        val texts = ReaderPages(FakeReaderMushafRepository(), Logger.withTag("test"))
        val listening = ReaderListening(controller, texts, state, mutableStateOf(follows), mutableStateOf(false))
        follow(listening, inText)
        // What was asked for as the reader opened is shown at once.
        listening.shown?.let { listening.onShown(it, inSight = true) }
        pages.turnedTo.clear()
        return listening
    }

    /** The voice moves the [pages] on screen from now on, and no others. */
    private fun TestScope.follow(
        listening: ReaderListening,
        inText: Boolean,
        aside: Boolean = false,
    ) {
        val touched = pages
        following?.cancel()
        following =
            backgroundScope.launch {
                listening.followVoice(touched, inText, follow = true, { it.ayah / 10 + 3 }, { aside }, onJump = {})
            }
        settle()
    }

    private fun TestScope.settle() {
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun TestScope.hear(
        ayah: Int,
        playing: Boolean = true,
    ) {
        state.value = state.value.copy(key = AyahKey(2, ayah), playing = playing)
        settle()
    }

    @Test
    fun aTurnTheReaderHeldBackLeavesThemWhereTheyAre() =
        runTest {
            for (inText in listOf(true, false)) {
                pages = TouchedPages(open = 8)
                hear(69)
                val listening = following(inText = inText)
                hear(70)
                pages.grab()
                settle()
                pages.letGo(on = 8)
                settle()
                assertTrue(listening.away)
                assertNull(listening.shown)
                hear(71)
                assertEquals(listOf(9), pages.turnedTo, "the next ayah does not try again")
            }
        }

    @Test
    fun aTurnTheReaderFinishedByHandIsFollowed() =
        runTest {
            val listening = following()
            hear(70)
            pages.grab()
            settle()
            assertNull(listening.shown, "the finger is still on the page")
            pages.letGo(on = 9)
            settle()
            assertFalse(listening.away)
            assertEquals(AyahKey(2, 70), listening.shown?.ayah)
        }

    @Test
    fun theNextAyahDoesNotTakeThePageFromTheFinger() =
        runTest {
            for (inText in listOf(true, false)) {
                pages = TouchedPages(open = 8)
                hear(65)
                val listening = following(inText = inText)
                pages.grab(over = 9)
                hear(66)
                pages.letGo(on = 9)
                settle()
                assertEquals(emptyList(), pages.turnedTo)
                assertTrue(listening.away)
            }
        }

    @Test
    fun aJumpOfTheReaderIsNotUndoneByTheNextAyah() =
        runTest {
            val listening = following()
            pages.letGo(on = 300)
            hear(70)
            assertEquals(emptyList(), pages.turnedTo)
            assertTrue(listening.away)
        }

    @Test
    fun aJumpInTheOneTextIsNotUndoneByTheNextAyah() =
        runTest {
            pages.turns = false
            pages.inSight = setOf(AyahKey(2, 69))
            val listening = following()
            pages.inSight = emptySet()
            hear(70)
            assertTrue(listening.away)
            assertNull(listening.shown)
        }

    @Test
    fun aPausedVoiceTheTimerMovedDoesNotScrollTheText() =
        runTest {
            val listening = following()
            pages.inSight = setOf(AyahKey(2, 69), AyahKey(2, 61))
            hear(61, playing = false)
            assertFalse(listening.away)
            assertNull(listening.shown, "in sight, though it may be cut by the edge")
        }

    @Test
    fun aRecitationThatEndedUnderTheFingerTurnsNothing() =
        runTest {
            val listening = following()
            hear(70)
            pages.grab()
            state.value = state.value.copy(active = false)
            settle()
            pages.letGo(on = 9)
            settle()
            assertNull(listening.shown)
            assertFalse(listening.away)

            state.value = state.value.copy(active = true)
            pages.inSight = setOf(AyahKey(2, 71))
            hear(71)
            assertFalse(listening.away)
            pages.turnedTo.clear()
            pages.grab(over = 9)
            hear(80)
            state.value = state.value.copy(active = false)
            pages.letGo(on = 9)
            settle()
            assertEquals(emptyList(), pages.turnedTo)
        }

    @Test
    fun aRecitationAskedForIsGoneToFromAnywhere() =
        runTest {
            val listening = following()
            pages.letGo(on = 300)
            listening.onPageSettled(inText = true) { false }
            listening.listen(AyahKey(2, 75))
            hear(75)
            assertEquals(listOf(9), pages.turnedTo)
            assertFalse(listening.away)
        }

    @Test
    fun aPausedAyahIsBroughtIntoSightAsTheReaderOpens() =
        runTest {
            state.value = state.value.copy(playing = false)
            val controller = ListeningController(TestLibrary(), backgroundScope, createPlayer = { TestPlayer() }) { it }
            val texts = ReaderPages(FakeReaderMushafRepository(), Logger.withTag("test"))
            val listening = ReaderListening(controller, texts, state, mutableStateOf(true), mutableStateOf(false))
            backgroundScope.launch { listening.followVoice(pages, inText = true, follow = true, pageOf = { 9 }) {} }
            settle()
            assertEquals(AyahKey(2, 69), listening.shown?.ayah)
        }

    /** The link changes the mode too: pages of their own are made for it, and open where it leads. */
    @Test
    fun aLinkIntoAnotherModeIsNotOvertakenByTheVoice() =
        runTest {
            for (inText in listOf(true, false)) {
                pages = TouchedPages(open = 8)
                hear(65)
                val listening = following(inText = !inText)
                val left = pages
                val departure = listening.leave()
                // The pages left are still on screen, with the next ayah on them.
                hear(66)
                assertTrue(listening.away)
                pages = TouchedPages(open = 300)
                follow(listening, inText)
                listening.arrive(departure, jump = Job(), left) { OpenPages(pages, inText) }
                hear(70)
                assertEquals(emptyList(), left.turnedTo + pages.turnedTo)
                assertNull(listening.shown)
                assertTrue(listening.away)
            }
        }

    @Test
    fun anotherModeWithoutAPlaceGoesOnWithTheVoice() =
        runTest {
            val listening = following(inText = false)
            pages = TouchedPages(open = 8)
            follow(listening, inText = true)
            assertFalse(listening.away)
            assertEquals(AyahKey(2, 69), listening.shown?.ayah)
            hear(70)
            assertEquals(listOf(9), pages.turnedTo)
        }

    @Test
    fun aPlaceWithTheAyahInSightIsWithTheVoice() =
        runTest {
            /** Goes to the open page, or to another, and says whether the reader is with the voice there. */
            suspend fun TestScope.meets(
                inText: Boolean,
                inSight: Set<AyahKey> = emptySet(),
                to: Int = 8,
            ): Boolean {
                pages = TouchedPages(open = 8)
                pages.inSight = inSight
                hear(69)
                val listening = following(inText = inText)
                val departure = listening.leave()
                pages.letGo(on = to)
                listening.arrive(departure, jump = launch {}, pages) { OpenPages(pages, inText) }
                return !listening.away
            }
            assertTrue(meets(inText = false))
            assertFalse(meets(inText = false, to = 300))
            assertTrue(meets(inText = true, inSight = setOf(AyahKey(2, 69))))
            assertFalse(meets(inText = true, inSight = setOf(AyahKey(2, 61))))
            // The text of the page left is still at hand.
            assertFalse(meets(inText = true, inSight = setOf(AyahKey(2, 69)), to = 300))
        }

    @Test
    fun aRecitationStartedOnTheWayIsGoneTo() =
        runTest {
            val listening = following()
            val departure = listening.leave()
            listening.listen(AyahKey(2, 75))
            pages.letGo(on = 300)
            listening.arrive(departure, jump = launch {}, pages) { OpenPages(pages, inText = true) }
            hear(75)
            assertEquals(listOf(9), pages.turnedTo)
            assertFalse(listening.away)
        }

    /** The automatic scroll and the reader's own voice: each has the page to itself from its first moment on. */
    private val others = listOf(ReaderSessions::beginScroll, { it.follow {} })

    private fun ReaderListening.sessions() =
        ReaderSessions(ScrollSession(mutableStateOf(false)), this, VoiceFollow({ true }, {}))

    @Test
    fun anotherSessionTakesBackWhatTheVoiceStillHadToShow() =
        runTest {
            for (begin in others) {
                pages = TouchedPages(open = 8)
                hear(65)
                val listening = following()
                hear(66)
                assertEquals(AyahKey(2, 66), listening.shown?.ayah)
                begin(listening.sessions())
                hear(66, playing = false)
                assertNull(listening.shown)
                // The way back is asked for, and leads to the paused ayah as ever.
                listening.returnToAyah { _, _ -> }
                assertEquals(AyahKey(2, 66), listening.shown?.ayah)
            }
        }

    /** The text stands still on its page all along, and tells nothing by itself. */
    @Test
    fun aTextThatWasOnlyAboutToGoToTheAyahOffersTheWayBack() =
        runTest {
            for (begin in others) {
                pages = TouchedPages(open = 8)
                hear(65)
                val listening = following()
                backgroundScope.launch { listening.noticeRests(pages) }
                hear(66)
                pages.inSight = setOf(AyahKey(2, 65))
                settle()
                assertFalse(listening.away)
                begin(listening.sessions())
                settle()
                assertTrue(listening.away)
            }
        }

    /**
     * The pause is told only after the page of the next ayah was found. Playing again, the voice takes the page as ever,
     * also when it was paused too shortly to be told at all.
     */
    @Test
    fun anAyahLookedUpAsAnotherSessionBeginsIsNotGoneTo() =
        runTest {
            for (begin in others) {
                pages = TouchedPages(open = 8)
                hear(69)
                val listening = following()
                begin(listening.sessions())
                hear(70)
                assertEquals(emptyList(), pages.turnedTo)
                assertNull(listening.shown)

                controller.playFrom(AyahKey(1, 1))
                settle()
                assertTrue(controller.state.value.playing)
                pages.letGo(on = 9)
                listening.onPageSettled(inText = false) { it == 10 }
                hear(80)
                assertEquals(listOf(10), pages.turnedTo)
            }
        }

    @Test
    fun aTurnThatEndsInAnotherSessionDoesNotMoveItsText() =
        runTest {
            for (begin in others) {
                pages = TouchedPages(open = 8)
                hear(69)
                val listening = following()
                hear(70)
                begin(listening.sessions())
                hear(70, playing = false)
                pages.inSight = setOf(AyahKey(2, 72))
                pages.finishTurn(on = 9)
                settle()
                assertNull(listening.shown)
                assertTrue(listening.away, "the page is there, its ayah is not")
            }
        }

    @Test
    fun aRecitationAskedForJustBeforeAnotherSessionDoesNotTurnItsPage() =
        runTest {
            for (begin in others) {
                pages = TouchedPages(open = 8)
                hear(65)
                val listening = following()
                listening.listen(AyahKey(2, 75))
                begin(listening.sessions())
                hear(75, playing = false)
                assertEquals(emptyList(), pages.turnedTo)
            }
        }

    /** The reader's own voice is followed from one mode into another. */
    @Test
    fun aTextOpenedInAnotherSessionIsNotTakenToThePausedAyah() =
        runTest {
            for (aside in listOf(true, false)) {
                pages = TouchedPages(open = 8)
                hear(69)
                val listening = following(inText = false)
                hear(69, playing = false)
                pages = TouchedPages(open = 8)
                follow(listening, inText = true, aside = aside)
                assertEquals(aside, listening.shown == null)
            }
        }

    /** Pages under a finger: a turn ends where the reader lets go of it. */
    private class TouchedPages(
        open: Int,
    ) : RecitedPages {
        private var open by mutableIntStateOf(open)
        private val turning = MutableStateFlow(false)
        private var turn = CompletableDeferred<Unit>()
        val turnedTo = mutableListOf<Int>()
        var inSight by mutableStateOf<Set<AyahKey>?>(null)
        override var turns = true

        /** Takes hold of the page, which ends the turn under way. Half of page [over] may show already. */
        fun grab(over: Int = open) {
            turning.value = true
            open = over
            turn.cancel()
        }

        /** The turn under way comes to its end by itself. */
        fun finishTurn(on: Int) {
            letGo(on)
            turn.complete(Unit)
        }

        fun letGo(on: Int) {
            open = on
            turning.value = false
        }

        override fun shows(index: Int) = index == open

        override fun showsInText(ayah: AyahKey) = inSight?.contains(ayah)

        override fun textRests(): Flow<Unit> = emptyFlow()

        override suspend fun rest() {
            turning.first { !it }
        }

        override suspend fun follow(
            index: Int,
            ayah: AyahKey?,
            onJump: () -> Unit,
        ) {
            if (index == open) return
            turnedTo += index
            turn = CompletableDeferred()
            turning.value = true
            turn.await()
        }

        override suspend fun showInText(ayah: AyahKey) = true
    }
}
