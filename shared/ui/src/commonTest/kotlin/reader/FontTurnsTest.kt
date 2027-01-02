package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class FontTurnsTest {
    @Test
    fun thePageOnScreenIsAskedForFirstThenTheNextThenTheOneBefore() =
        reader(page = 47) {
            // The page on screen is not always the first to be composed.
            open(46, 48, 47)
            assertEquals(listOf(47), asked)
            arrives(47)
            assertEquals(listOf(47, 48), asked)
            arrives(48)
            assertEquals(listOf(47, 48, 46), asked)
        }

    @Test
    fun twoFacingPagesAreAskedForTogetherAndTheNextPairOneByOne() =
        reader(page = 47, spread = true) {
            open(45, 46, 47, 48, 49, 50)
            assertEquals(listOf(47, 48), asked)
            arrives(47)
            assertEquals(listOf(47, 48), asked, "the left page of the pair shares the line with the next pair")
            listOf(48, 49, 50, 46).forEach(::arrives)
            assertEquals(listOf(47, 48, 49, 50, 46, 45), asked)
        }

    @Test
    fun aPageTurnedToIsAskedForAtOnceAndOnlyOnce() =
        reader(page = 47) {
            open(46, 47, 48)
            turnTo(48)
            assertEquals(listOf(47, 48), asked, "the page turned to waited for the one left")
            open(49)
            arrives(47)
            assertEquals(listOf(47, 48), asked)
            arrives(48)
            assertEquals(listOf(47, 48, 49), asked)
            listOf(49, 46).forEach(::arrives)
            assertEquals(listOf(47, 48, 49, 46), asked)
        }

    @Test
    fun aPageTurnedBackToDoesNotWaitForTheOnesAskedForBeforeIt() =
        reader(page = 47) {
            open(46, 47, 48)
            turnTo(46, leaving = listOf(48))
            assertEquals(listOf(47, 46), asked)
        }

    @Test
    fun aFontThatFailsLetsTheNextGoOn() =
        reader(page = 47) {
            open(46, 47, 48)
            fails(47)
            fails(48)
            assertEquals(listOf(47, 48, 46), asked)
        }

    @Test
    fun aFontThatNeverEndsKeepsNobodyWaitingForGood() =
        reader(page = 47) {
            open(46, 47, 48)
            test.advanceTimeBy(60_000)
            assertEquals(setOf(46, 47, 48), asked.toSet())
        }

    @Test
    fun aPageLeftBehindHoldsNobodyBack() =
        reader(page = 300) {
            open(299, 300, 301)
            turnTo(47, leaving = listOf(299, 300, 301))
            open(46, 47, 48)
            listOf(47, 48).forEach(::arrives)
            assertEquals(listOf(300, 47, 48, 46), asked)
        }

    @Test
    fun aPageTriedAgainStillGoesBeforeItsNeighboursOnceItsFirstTryHasLeft() =
        reader(page = 47) {
            val first = open(47)
            open(47, 48)
            first.cancel()
            settle()
            assertEquals(listOf(47, 47), asked)
        }

    private fun reader(
        page: Int,
        spread: Boolean = false,
        check: TestReader.() -> Unit,
    ) = runTest {
        TestReader(this, page, spread).run {
            check()
            jobs.values.forEach(Job::cancel)
        }
    }

    private class TestReader(
        val test: TestScope,
        page: Int,
        private val spread: Boolean,
    ) {
        // A pager that is not laid out does not turn: another one stands at the page turned to.
        private var position by mutableStateOf(positionAt(page))
        private val turns = FontTurns()
        private val fonts = mutableMapOf<Int, CompletableDeferred<Unit>>()
        val jobs = mutableMapOf<Int, Job>()
        val asked = mutableListOf<Int>()

        fun open(vararg pages: Int): Job {
            for (page in pages) {
                fonts[page] = CompletableDeferred()
                jobs[page] =
                    test.backgroundScope.launch {
                        runCatching {
                            turns.take({ position.order(page - 1) }) { turn ->
                                turn()
                                asked += page
                                fonts.getValue(page).await()
                            }
                        }
                    }
            }
            settle()
            return jobs.getValue(pages.last())
        }

        /** The pages too far from [page] leave in the same frame. */
        fun turnTo(
            page: Int,
            leaving: List<Int> = emptyList(),
        ) {
            position = positionAt(page)
            leaving.forEach { jobs.getValue(it).cancel() }
            settle()
        }

        fun arrives(page: Int) {
            fonts.getValue(page).complete(Unit)
            settle()
        }

        fun fails(page: Int) {
            fonts.getValue(page).completeExceptionally(IllegalStateException("offline"))
            settle()
        }

        private fun positionAt(page: Int) = ReaderPosition(ReadingAnchor(page - 1), vertical = false, spread = spread)

        /** Time for the pages composed together to gather, and for each to hear of the others' changes. */
        fun settle() {
            repeat(3) {
                Snapshot.sendApplyNotifications()
                test.advanceTimeBy(100)
                test.runCurrent()
            }
        }
    }
}
