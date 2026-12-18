package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.AyahKey

/** One take at a time. Deliver events on the main thread, including the last decisions before [RecitationEvent.Ended]. */
internal interface Reciter {
    /**
     * A null passage lets Tilawa find the reciter anywhere in the Quran. [pronunciation] turns on its Pronunciation
     * Mode for this take: the same session then also reports harakat, makharij and tajweed classes.
     */
    fun start(
        passage: Passage?,
        pronunciation: Boolean,
        emit: (RecitationEvent) -> Unit,
    )

    /** Stop the microphone and drain decisions. */
    fun stop()

    /** Discard an interrupted take, including outstanding permission and download callbacks. */
    fun cancel()
}

internal sealed interface RecitationEvent {
    data class Loading(
        val fraction: Float,
    ) : RecitationEvent

    data object Listening : RecitationEvent

    /** Only ambiguous positions have alternatives. Never navigate to one until the tracker commits. */
    data class Searching(
        val candidates: List<AyahKey> = emptyList(),
        val places: List<RecitationLocation> = emptyList(),
    ) : RecitationEvent

    /** The best observed word while locked. Numbers are Tilawa's, before mapping to the printed page. */
    data class Heard(
        val surah: Int,
        val ayah: Int,
        val word: Int,
        val startAyah: Int = ayah,
        val startWord: Int = word,
        val startSurah: Int = surah,
    ) : RecitationEvent

    /** A warning is withdrawn when neither flag is set. Tilawa keeps its id through all decisions. */
    data class Check(
        val id: String,
        val surah: Int,
        val ayah: Int,
        val word: Int,
        val errorClass: String,
        val confirmed: Boolean,
        val provisional: Boolean = false,
    ) : RecitationEvent

    data object Ended : RecitationEvent

    enum class Failure : RecitationEvent { DENIED, MICROPHONE, LOAD, ENGINE }
}

/** The native SDKs use the same reference, including words that differ from the printed page. */
class RecitationLocation(
    val surah: Int,
    val ayah: Int,
    val word: Int,
)

/** Tilawa can hold a lock while it distinguishes two copies of a passage. Wait before turning the page. */
internal fun recitationPosition(
    state: String,
    held: Boolean,
    observed: List<RecitationLocation>,
    hypotheses: List<RecitationLocation>,
    start: RecitationLocation?,
): RecitationEvent {
    val best = observed.firstOrNull()
    return when {
        state == "ambiguous" -> {
            val places = hypotheses + observed
            RecitationEvent.Searching(places.mapNotNull { AyahKey.of(it.surah, it.ayah) }.distinct(), places)
        }

        state == "locked" && !held && best != null -> {
            val first = start ?: best
            RecitationEvent.Heard(best.surah, best.ayah, best.word, first.ayah, first.word, first.surah)
        }

        else -> {
            RecitationEvent.Searching()
        }
    }
}

/** Only a due omission has enough evidence for an early warning. Other suspicions can be fleeting. */
internal fun RecitationLocation.decision(
    id: String,
    errorClass: String,
    state: String,
    due: Boolean,
): RecitationEvent.Check? {
    val provisional = state == "suspected" && due
    val final = state == "confirmed" || state == "resolved" || state == "uncertain"
    if (!provisional && !final) return null
    return RecitationEvent.Check(id, surah, ayah, word, errorClass, state == "confirmed", provisional)
}

/** Retain the engine across takes in practice mode and release it on disposal. */
@Composable
internal expect fun rememberReciter(): Reciter
