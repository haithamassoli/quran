package com.haithamassoli.aywabayan.reminders

import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.ui.wird.WirdReply
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WirdNoticeTest {
    private val zone = ZoneId.of("Asia/Amman")

    @Test
    fun theReminderStaysUntilTheEndOfItsDay() {
        val evening =
            LocalDateTime
                .of(2026, 12, 20, 21, 0)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals(3 * HOUR, wirdTimeout(TODAY, evening, zone))
        // A reply to yesterday's reminder, after midnight, does not vanish at once.
        assertTrue(wirdTimeout(TODAY - 1, evening, zone) > 0)
    }

    @Test
    fun aReplyCarriesWhatItsUndoTakesBack() {
        val reply = WirdReply("", "", listOf(WirdAnswer.WEEK, WirdAnswer.UNDO), TODAY, "resume")
        val notice = reply.notice("18")
        assertEquals("resume", notice.undo)
        assertEquals(TODAY, notice.day)
        assertEquals("18", notice.part)
        // Nothing to take back: no undo travels with the buttons.
        assertNull(WirdReply("", "", emptyList(), TODAY, "").notice("").undo)
    }

    private companion object {
        /** 2026-12-20. */
        const val TODAY = 20_807
        const val HOUR = 3_600_000L
    }
}
