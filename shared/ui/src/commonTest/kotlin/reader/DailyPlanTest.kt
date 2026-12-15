package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.data.settings.DailyPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DailyPlanTest {
    @Test
    fun pageNumbersAcceptArabicDigitsAndRespectMushafBounds() {
        assertEquals(604, practicePageNumber("٦٠٤"))
        assertEquals(13, practicePageNumber(" 13 "))
        assertEquals(99, practicePageNumber("۹۹"))
        for (invalid in listOf("", "٠", "٦٠٥", "-1", "1234", "١a")) assertNull(practicePageNumber(invalid))
    }

    @Test
    fun changingReviewGoalsPreservesCompletionsAndChangingTheLessonRestarts() {
        val existing = DailyPlan(23, 9, checkedDay = 12, checked = setOf(29))
        val edited = existing.copy(far = 5).adjusted(existing, 12)
        assertEquals(9, edited.startDay)
        assertEquals(setOf(29), edited.completed(12))
        assertTrue(edited.completed(13).isEmpty())
        for (plan in listOf(existing.copy(startPage = 29), existing.copy(fresh = 3))) {
            val restarted = plan.adjusted(existing, 12)
            assertEquals(12, restarted.startDay)
            assertTrue(restarted.completed(12).isEmpty())
        }
    }

    @Test
    fun theToolsSheetSumsUpTodaysChecklistAndNamesTheFirstPageLeft() {
        val first = DailyPlan(startPage = 10, startDay = 100, fresh = 2, near = 0, far = 0)
        assertEquals(DailyProgress(0, 2, DailyItem(DailyPart.FRESH, 10)), first.progress(100))
        val ticked = first.copy(checkedDay = 100, checked = setOf(10))
        assertEquals(DailyProgress(1, 2, DailyItem(DailyPart.FRESH, 11)), ticked.progress(100))
        // Ticks belong to their day: the next day starts the count again.
        assertEquals(0, ticked.progress(101).done)
        val done = first.copy(checkedDay = 100, checked = setOf(10, 11))
        assertEquals(DailyProgress(2, 2, null), done.progress(100))
        // A day later the new lesson comes first, then the review of yesterday's pages.
        val reviewing = DailyPlan(startPage = 10, startDay = 100, fresh = 2, near = 2, far = 0)
        val tomorrow = reviewing.progress(101)
        assertEquals(4, tomorrow.total)
        assertEquals(DailyItem(DailyPart.FRESH, 12), tomorrow.next)
    }
}
