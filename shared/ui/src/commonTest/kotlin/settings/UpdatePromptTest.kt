package com.haithamassoli.aywabayan.ui.settings

import com.haithamassoli.aywabayan.data.settings.UpdatePromptRecord
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class UpdatePromptTest {
    private val putOff = Instant.parse("2026-12-21T09:00:00Z")
    private val later = laterRecord("7", putOff)

    @Test
    fun laterWaitsThreeDaysForTheSameVersionOnly() {
        assertTrue(UpdatePromptRecord().dueFor("7", putOff), "never put off")
        assertFalse(later.dueFor("7", putOff + UpdatePrompt.LATER - 1.hours))
        assertTrue(later.dueFor("7", putOff + UpdatePrompt.LATER))
        assertTrue(later.dueFor("8", putOff + 1.hours), "a newer version is offered at once")
    }

    @Test
    fun aClockSetBackNeverShortensTheWait() {
        assertFalse(later.dueFor("7", putOff - 30.hours))
    }
}
