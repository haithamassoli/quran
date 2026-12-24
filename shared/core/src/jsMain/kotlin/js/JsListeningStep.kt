@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.listening.ListeningStep
import com.haithamassoli.aywabayan.core.listening.SurahInVoice
import com.haithamassoli.aywabayan.core.listening.after
import com.haithamassoli.aywabayan.core.practice.Reciters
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

@JsExport
class JsSurahInVoice internal constructor(
    next: SurahInVoice,
) {
    val surah = next.surah
    val reciter = next.reciter.id
}

/** What is heard after [surah] in the voice of [reciter]: [shuffle] is "off", "surah", "reciter" or "all". */
@JsExport
fun listeningAfter(
    shuffle: String,
    surah: Int,
    reciter: String,
): JsSurahInVoice =
    JsSurahInVoice(ListeningShuffle.valueOf(shuffle.uppercase()).after(SurahInVoice(surah, Reciters.require(reciter))))

/** Position and timer decision after an uninterrupted ayah. [nextSurah] is what follows the surah. */
@JsExport
fun listeningStep(
    surah: Int,
    ayah: Int,
    nextSurahResume: Int,
    endOfSurah: Boolean,
    expired: Boolean,
    nextSurah: Int,
): JsListeningStep = JsListeningStep(advance(AyahKey(surah, ayah), nextSurahResume, endOfSurah, expired, nextSurah))

/** Continuous sky palette index for an IANA zone, minutes east of UTC, ordinal date and local minute. */
@JsExport
fun listeningSky(
    zoneId: String,
    offsetMinutes: Int,
    dayOfYear: Int,
    localMinutes: Int,
): Double = sky(zoneId, offsetMinutes, dayOfYear, localMinutes)
