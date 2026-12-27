package com.haithamassoli.aywabayan.ui.hifz

import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.offsetAt
import kotlin.time.Instant

internal actual fun phoneOffset(instant: Instant): UtcOffset = TimeZone.currentSystemDefault().offsetAt(instant)
