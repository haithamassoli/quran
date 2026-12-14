package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS

data class ListeningStep(
    val key: AyahKey,
    val stop: Boolean,
)

/** Called only on natural completion. Even an expired timer leaves the next unheard ayah ready to play. */
fun listeningStep(
    current: AyahKey,
    nextSurahResume: Int,
    endOfSurah: Boolean,
    expired: Boolean,
): ListeningStep {
    val next = AyahKey.of(current.surah, current.ayah + 1)
    val surah = current.surah + 1
    return when {
        next != null -> ListeningStep(next, expired)
        endOfSurah || expired || current.surah == TOTAL_SURAHS -> ListeningStep(AyahKey(current.surah, 1), true)
        else -> ListeningStep(AyahKey.of(surah, nextSurahResume) ?: AyahKey(surah, 1), false)
    }
}
