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
}
