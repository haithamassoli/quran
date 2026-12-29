package com.haithamassoli.aywabayan.reminders

import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import kotlin.test.Test
import kotlin.test.assertEquals

/** Android never changes the sound or usage of a channel that exists, so the ids must stay apart. */
class ReminderChannelTest {
    private fun channel(
        sound: String,
        overSilent: Boolean,
    ) = ReminderEvent(0, "", "", sound, overSilent = overSilent).channelId

    @Test
    fun remindersKeepTheirChannelWhileTheSwitchIsOff() {
        for (sound in listOf("adhan_mishary", "dhikr_morning", "tone_01", "default", "silent")) {
            assertEquals("reminder_$sound", channel(sound, overSilent = false))
        }
    }

    @Test
    fun onlyAnAudibleReminderMovesToTheAlarmChannel() {
        for (sound in listOf("adhan_mishary", "dhikr_morning", "tone_01", "default")) {
            assertEquals("silenced_$sound", channel(sound, overSilent = true))
        }
        assertEquals("reminder_silent", channel("silent", overSilent = true))
    }
}
