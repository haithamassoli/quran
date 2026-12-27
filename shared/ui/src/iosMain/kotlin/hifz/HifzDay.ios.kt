package com.haithamassoli.aywabayan.ui.hifz

import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toNSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.defaultTimeZone
import platform.Foundation.resetSystemTimeZone
import kotlin.time.Instant

internal actual fun phoneOffset(instant: Instant): UtcOffset {
    // The process keeps the zone it began with, and the reader may have travelled since. The default zone is the
    // system's, and follows it here, unless a test sets another.
    NSTimeZone.resetSystemTimeZone()
    return UtcOffset(seconds = NSTimeZone.defaultTimeZone.secondsFromGMTForDate(instant.toNSDate()).toInt())
}
