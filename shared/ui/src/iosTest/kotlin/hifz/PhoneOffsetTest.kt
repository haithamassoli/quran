package com.haithamassoli.aywabayan.ui.hifz

import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import platform.Foundation.NSTimeZone
import platform.Foundation.defaultTimeZone
import platform.Foundation.setDefaultTimeZone
import platform.Foundation.timeZoneWithName
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** The simulators of CI are set to UTC, where a wrong sign or a summer time taken from today would not show. */
class PhoneOffsetTest {
    private val before = NSTimeZone.defaultTimeZone

    @AfterTest
    fun restore() = NSTimeZone.setDefaultTimeZone(before)

    @Test
    fun followsTheZoneAndItsSummerTime() {
        for (name in listOf("Africa/Cairo", "America/New_York", "Asia/Kolkata")) {
            NSTimeZone.setDefaultTimeZone(checkNotNull(NSTimeZone.timeZoneWithName(name)))
            for (at in listOf("2026-01-15T22:30:00Z", "2026-07-15T22:30:00Z")) {
                val instant = Instant.parse(at)
                assertEquals(TimeZone.of(name).offsetAt(instant), phoneOffset(instant), "$name at $at")
            }
        }
    }
}
