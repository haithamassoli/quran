package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS

data class ListeningStep(
    val key: AyahKey,
    val stop: Boolean,
)

/**
 * Called only on natural completion. Even an expired timer leaves the next unheard ayah ready to play.
 *
 * @param nextSurah what follows the surah, see [ListeningShuffle.after]; past the last one the recitation stops.
 */
fun listeningStep(
    current: AyahKey,
    nextSurahResume: Int,
    endOfSurah: Boolean,
    expired: Boolean,
    nextSurah: Int = current.surah + 1,
): ListeningStep {
    val next = AyahKey.of(current.surah, current.ayah + 1)
    return when {
        next != null -> ListeningStep(next, expired)
        endOfSurah || expired || nextSurah > TOTAL_SURAHS -> ListeningStep(AyahKey(current.surah, 1), true)
        else -> ListeningStep(AyahKey.of(nextSurah, nextSurahResume) ?: AyahKey(nextSurah, 1), false)
    }
}
