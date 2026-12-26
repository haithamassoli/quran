package com.haithamassoli.aywabayan.ui.settings

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.settings.ReviewPromptRecord
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TODAY = 20_000L

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewMomentsTest {
    private val loyal = ReviewPromptRecord(firstDay = TODAY - 10, lastDay = TODAY, activeDays = 6)
    private val settings = FakeSettingsRepository().apply { reviewPrompt.value = loyal }
    private var reciting = false
    private var shown = 0
    private val moments = ReviewMoments(settings, Logger, { reciting }, { TODAY })

    private suspend fun rest() = moments.ask { { shown++ } }

    @Test
    fun aRestAsksOnlyAfterAReadingAndOnlyOnce() =
        runTest {
            rest()
            assertEquals(0, shown, "nothing was read")
            moments.earn()
            rest()
            assertEquals(1, shown)
            assertEquals(TODAY, settings.reviewPrompt.value.askedDay)
            moments.earn()
            rest()
            assertEquals(1, shown, "asked today")
        }

    @Test
    fun aRecitationPutsTheAskOffToTheNextRest() =
        runTest {
            moments.earn()
            reciting = true
            rest()
            assertEquals(0, shown)
            reciting = false
            rest()
            assertEquals(1, shown)
        }

    @Test
    fun aPromptThatNeverShowedDoesNotUseUpTheTurn() =
        runTest {
            moments.earn()
            // The reader closes the index while the store still prepares.
            val left = launch { moments.ask { awaitCancellation() } }
            runCurrent()
            left.cancel()
            runCurrent()
            assertEquals(loyal, settings.reviewPrompt.value)
            // The store has no prompt: no connection, or an app not installed from it.
            moments.ask { null }
            assertEquals(loyal, settings.reviewPrompt.value)
            moments.earn()
            rest()
            assertEquals(1, shown)
        }
}
