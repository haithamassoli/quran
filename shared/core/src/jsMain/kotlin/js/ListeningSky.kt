@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.listening.listeningSky as sky

/** Continuous sky palette index for an IANA zone, minutes east of UTC, ordinal date and local minute. */
@JsExport
fun listeningSky(
    zoneId: String,
    offsetMinutes: Int,
    dayOfYear: Int,
    localMinutes: Int,
): Double = sky(zoneId, offsetMinutes, dayOfYear, localMinutes)
