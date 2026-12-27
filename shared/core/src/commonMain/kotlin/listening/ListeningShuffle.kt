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
 * is the reader's to choose. In order, the surah after «الناس» is past [TOTAL_SURAHS], where [listeningStep] stops.
 */
fun ListeningShuffle.after(
    current: SurahInVoice,
    random: Random = Random,
): SurahInVoice {
    fun surah() = ((1..TOTAL_SURAHS) - current.surah).random(random)

    fun reciter() =
        Reciters.all
            .filter { it.numbering == current.reciter.numbering && it != current.reciter }
            .random(random)

    return when (this) {
        ListeningShuffle.OFF -> current.copy(surah = current.surah + 1)
        ListeningShuffle.SURAH -> current.copy(surah = surah())
        ListeningShuffle.RECITER -> current.copy(reciter = reciter())
        ListeningShuffle.ALL -> SurahInVoice(surah(), reciter())
    }
}
