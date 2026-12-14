@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningStep
import com.haithamassoli.aywabayan.core.listening.listeningSky as sky
import com.haithamassoli.aywabayan.core.listening.listeningStep as advance

@JsExport
class JsListeningStep internal constructor(
    step: ListeningStep,
) {
    val surah = step.key.surah
    val ayah = step.key.ayah
    val stop = step.stop
}

/** Position and timer decision after an uninterrupted ayah. */
@JsExport
fun listeningStep(
    surah: Int,
    ayah: Int,
    nextSurahResume: Int,
    endOfSurah: Boolean,
    expired: Boolean,
): JsListeningStep = JsListeningStep(advance(AyahKey(surah, ayah), nextSurahResume, endOfSurah, expired))

/** Continuous sky palette index for an IANA zone, minutes east of UTC, ordinal date and local minute. */
@JsExport
fun listeningSky(
    zoneId: String,
    offsetMinutes: Int,
    dayOfYear: Int,
    localMinutes: Int,
): Double = sky(zoneId, offsetMinutes, dayOfYear, localMinutes)
