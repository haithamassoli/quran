package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import kotlin.random.Random

/** What is drawn by lot when a surah ends, on every platform. The rest stays as the reader chose it. */
enum class ListeningShuffle {
    /** In the order of the mushaf, with the same voice. */
    OFF,

    /** Another surah, with the same voice. */
    SURAH,

    /** The same surah, with another voice of the same riwaya. */
    RECITER,
    ALL,
}

data class SurahInVoice(
    val surah: Int,
    val reciter: Reciter,
)

/**
 * What is heard after [current]. A draw is never what was just heard: hearing it again would look like nothing had
 * been drawn. A drawn voice recites the riwaya of the one before: the words of another differ from the mushaf's, which
 * is the reader's to choose, and it has recorded the surah it is drawn for. Where the riwaya has no other voice with
 * the surah, the present one stays, with another of its surahs if need be. In order, a voice goes on to its next
 * surah; after its last one the surah is past [TOTAL_SURAHS], where [listeningStep] stops.
 */
fun ListeningShuffle.after(
    current: SurahInVoice,
    random: Random = Random,
): SurahInVoice {
    fun surah(of: List<Int>) = (of - current.surah).random(random)

    fun ownSurah() = current.copy(surah = surah(current.reciter.surahs))

    fun inAnotherVoice(surah: Int): SurahInVoice? =
        Reciters.all
            .filter { it.riwaya == current.reciter.riwaya && it != current.reciter && it.recites(surah) }
            .randomOrNull(random)
            ?.let { SurahInVoice(surah, it) }

    return when (this) {
        ListeningShuffle.OFF -> current.copy(surah = current.reciter.surahAfter(current.surah) ?: (TOTAL_SURAHS + 1))
        ListeningShuffle.SURAH -> ownSurah()
        ListeningShuffle.RECITER -> inAnotherVoice(current.surah) ?: ownSurah()
        ListeningShuffle.ALL -> inAnotherVoice(surah((1..TOTAL_SURAHS).toList())) ?: ownSurah()
    }
}
