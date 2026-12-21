package com.haithamassoli.aywabayan.ui.settings

import com.haithamassoli.aywabayan.data.settings.ReviewPromptRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReviewPromptTest {
    private val start = 20_000L

    /** A reader seen on each of [days], counted from [start]. */
    private fun seen(vararg days: Long): ReviewPromptRecord =
        days.fold(ReviewPromptRecord()) { record, day -> record.seenOn(start + day) }

    @Test
    fun aDayCountsOnceAndAClockSetBackCountsNothing() {
        val record = seen(0, 0, 1, 1, 3)
        assertEquals(ReviewPromptRecord(firstDay = start, lastDay = start + 3, activeDays = 3), record)
        assertEquals(record, record.seenOn(start + 2))
    }

    @Test
    fun theAppAsksOnlyAReaderWhoKeptComingBack() {
        // Five days, but all in the first week: too soon.
        assertFalse(seen(0, 1, 2, 3, 4).dueOn(start + 6))
        // A week since the first day, but only four days of reading.
        assertFalse(seen(0, 2, 4, 7).dueOn(start + 7))
        val loyal = seen(0, 2, 4, 6, 8)
        assertTrue(loyal.dueOn(start + 8))
        assertFalse(ReviewPromptRecord().dueOn(start), "never seen")
    }

    @Test
    fun theAppDoesNotAskAgainSoonNorAfterTheReaderWentToTheStore() {
        val asked = seen(0, 2, 4, 6, 8).copy(askedDay = start + 8)
        assertFalse(asked.dueOn(start + 8 + ReviewPrompt.DAYS_BETWEEN_ASKS - 1))
        assertTrue(asked.dueOn(start + 8 + ReviewPrompt.DAYS_BETWEEN_ASKS))
        // A clock that was set ahead when the app asked must not silence it for good.
        assertTrue(asked.dueOn(start + 7))

        assertFalse(seen(0, 2, 4, 6, 8).copy(storeOpened = true).dueOn(start + 30))
    }
}
