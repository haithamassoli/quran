package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.ReminderKind
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The switches and the preview, as a host sees them. */
class OverSilentTest {
    private class Host : ReminderHost {
        val saved = mutableListOf<ReminderSettings>()
        val previews = mutableListOf<Triple<String, ReminderKind, Boolean>>()
        var alarmRequests = 0

        override fun save(json: String) {
            saved += readSettings(json)
        }

        override fun preview(
            sound: String,
            kind: ReminderKind,
            overSilent: Boolean,
        ) {
            previews += Triple(sound, kind, overSilent)
        }

        override fun requestAlarmAccess() {
            alarmRequests++
        }

        override fun requestPermission() = Unit

        override fun requestExactAlarms() = Unit

        override fun openBackgroundSettings() = Unit

        override fun incrementTasbih() = Unit

        override fun showTasbih(visible: Boolean) = Unit
    }

    private val host = Host().also { Reminders.attach(it, "") }

    @AfterTest
    fun reset() {
        Reminders.alarms.report(AlarmAccess.ALLOWED)
        Reminders.permission(allowed = false, BackgroundAccess.OPTIMIZED)
        Reminders.attach(Host(), "")
    }

    @Test
    fun theSwitchWaitsForTheAlarmsAndStaysOffWhenTheyAreRefused() {
        Reminders.alarms.report(AlarmAccess.NOT_ASKED)
        Reminders.alarms.turn(true)
        // A foreground refresh while the system dialog is up must not count as an answer.
        Reminders.alarms.report(AlarmAccess.NOT_ASKED)
        assertEquals(1, host.alarmRequests)
        assertTrue(host.saved.isEmpty())
        Reminders.alarms.report(AlarmAccess.DENIED)
        assertTrue(!Reminders.settings.value.prayerOverSilent)

        // Access granted later in system settings does not turn on a switch the reader left off.
        Reminders.alarms.report(AlarmAccess.ALLOWED)
        assertTrue(host.saved.isEmpty())

        Reminders.alarms.report(AlarmAccess.DENIED)
        Reminders.alarms.turn(true)
        Reminders.alarms.report(AlarmAccess.ALLOWED)
        assertTrue(host.saved.single().prayerOverSilent)
        assertTrue(!host.saved.single().dhikrOverSilent)
        Reminders.alarms.turn(false)
        assertTrue(!host.saved.last().prayerOverSilent)
    }

    @Test
    fun thePreviewPlaysLikeTheRealAlert() {
        val settings = ReminderSettings(prayerSound = "tone_01", dailyKinds = setOf("salawat"))
        Reminders.save(settings.copy(prayerOverSilent = true))
        // Without notification access the preview waits, then plays once.
        Reminders.preview(ReminderKind.ADHAN)
        assertTrue(host.previews.isEmpty())
        repeat(2) { Reminders.permission(allowed = true, BackgroundAccess.AVAILABLE) }
        Reminders.preview(ReminderKind.DHIKR)
        Reminders.save(settings.copy(dhikrOverSilent = true))
        Reminders.preview(ReminderKind.ADHAN)
        Reminders.preview(ReminderKind.DHIKR)
        assertEquals(
            listOf(
                Triple("tone_01", ReminderKind.ADHAN, true),
                Triple("dhikr_salawat", ReminderKind.DHIKR, false),
                Triple("tone_01", ReminderKind.ADHAN, false),
                Triple("dhikr_salawat", ReminderKind.DHIKR, true),
            ),
            host.previews,
        )
    }
}
