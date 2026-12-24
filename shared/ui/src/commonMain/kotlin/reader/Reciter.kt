package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.practice.Madd
import com.haithamassoli.aywabayan.core.practice.Slip
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What one take listens for. */
internal data class TakeRequest(
    /** `null` lets Tilawa find the reciter anywhere in the Quran. */
    val passage: Passage?,
    /** What the same session also reports besides the words, with Tilawa's Pronunciation Mode; nothing leaves it off. */
    val checks: Set<CheckGroup> = emptySet(),
    /** The microphone may go on after the app has left the screen; the take is still started from the screen. */
    val background: Boolean = false,
    /** Keeps the voice for the review ([RecitationEvent.Recorded]). «تتبّع التلاوة» has none, and keeps nothing. */
    val record: Boolean = false,
)

/**
 * The voice of one take, a file in the app's cache: on this device alone, out of every backup, and gone once
 * [delete]d. Whoever receives it deletes it.
 */
internal class TakeRecording(
    val path: String,
    val delete: () -> Unit,
)

/** One take at a time. Deliver events on the main thread, including the last decisions before [RecitationEvent.Ended]. */
internal interface Reciter {
    fun start(
        request: TakeRequest,
        emit: (RecitationEvent) -> Unit,
    )

    /** Stop the microphone and drain decisions. */
    fun stop()

    /**
     * The sound of «وضع المعلّم», and with [vibrate] its vibration, over the open microphone and with the phone locked.
     */
    fun alert(vibrate: Boolean)

    /** One short vibration, unlike the teacher's: the reader made a mistake, and the take goes on. */
    fun nudge()

    /** Discard an interrupted take, including outstanding permission and download callbacks. */
    fun cancel()
}

internal sealed interface RecitationEvent {
    data class Loading(
        val fraction: Float,
    ) : RecitationEvent

    data object Listening : RecitationEvent

    /**
     * Only ambiguous positions have alternatives. Never navigate to one until the tracker commits. A [held] lock is
     * not lost: the tracker waits before it says more.
     */
    data class Searching(
        val candidates: List<AyahKey> = emptyList(),
        val places: List<RecitationLocation> = emptyList(),
        val held: Boolean = false,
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

    /** These words were not read after all: Tilawa first took the recitation for the opening it was told to expect. */
    data class Withdrawn(
        val words: List<RecitationLocation>,
    ) : RecitationEvent

    /**
     * A warning is withdrawn when no flag is set. Tilawa keeps its id through all decisions. One that is [suspected]
     * but not [provisional] can be fleeting: it is not shown until the reader has
     * gone on past the word for long enough ([Suspicions]).
     */
    data class Check(
        val id: String,
        val surah: Int,
        val ayah: Int,
        val word: Int,
        val errorClass: String,
        val confirmed: Boolean,
        val provisional: Boolean = false,
        val suspected: Boolean = provisional,
        val slip: Slip? = null,
        val madd: Madd? = null,
    ) : RecitationEvent

    /** The take has to finish: from its notification on Android, or on iOS when a call took the microphone for good. */
    data object StopRequested : RecitationEvent

    /** The system did not let this take keep the microphone off the screen. */
    data object ScreenOnly : RecitationEvent

    /** Comes before [Ended], for a take that asked for it and could keep it. */
    data class Recorded(
        val recording: TakeRecording,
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

/**
 * From this many places on, Tilawa has heard nothing to tell them by. Since version 3 it takes silence and noise for a
 * syllable, and lists the 64 places its tracker holds at most, or one fewer when two of them touch. So does the first
 * syllable of a real take, and an opening like «يا أيها الذين آمنوا»: they lose only a hint, until the next word. A
 * phrase worth comparing has about 30 at most.
 *
 * The web app has the same rule in `voice-position.ts` (apps/web); change both.
 */
private const val TOO_MANY = 40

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
        state == "ambiguous" && observed.size < TOO_MANY -> {
            val places = hypotheses + observed
            RecitationEvent.Searching(places.mapNotNull { AyahKey.of(it.surah, it.ayah) }.distinct(), places)
        }

        state == "locked" && !held && best != null -> {
            val first = start ?: best
            RecitationEvent.Heard(best.surah, best.ayah, best.word, first.ayah, first.word, first.surah)
        }

        else -> {
            RecitationEvent.Searching(held = state == "locked")
        }
    }
}

/**
 * Only a due omission has enough evidence for an early warning. Other suspicions can be fleeting. [sounds] are the
 * phonemes expected and heard, which only a [Slip] makes readable, and [json] is the whole event.
 */
internal fun RecitationLocation.decision(
    id: String,
    errorClass: String,
    state: String,
    due: Boolean,
    sounds: Pair<String?, String?> = null to null,
    json: String = "",
): RecitationEvent.Check? {
    val suspected = state == "suspected"
    val final = state == "confirmed" || state == "resolved" || state == "uncertain"
    if (!suspected && !final) return null
    val slip = Slip.of(errorClass, sounds.first, sounds.second)
    return RecitationEvent.Check(
        id = id,
        surah = surah,
        ayah = ayah,
        word = word,
        errorClass = errorClass,
        confirmed = state == "confirmed",
        provisional = suspected && due,
        suspected = suspected,
        slip = slip,
        madd = if (CheckGroup.ofClass(errorClass) == CheckGroup.MADD) maddOf(json, AyahKey.of(surah, ayah)) else null,
    )
}

/**
 * The length of a madd, which the native SDKs have only in the event's JSON. The field is optional, and Tilawa 3 leaves
 * it out: its notes on a madd stand without counts.
 */
private fun maddOf(
    json: String,
    ayah: AyahKey?,
): Madd? =
    try {
        eventJson.decodeFromString<MaddEvent>(json).madd?.let { Madd.of(it.rule, it.held, ayah) }
    } catch (_: IllegalArgumentException) {
        // Another shape in a later engine: the note stands without its counts.
        null
    }

@Serializable
private class MaddEvent(
    val madd: Length? = null,
) {
    @Serializable
    class Length(
        val rule: String,
        val held: Double,
    )
}

private val eventJson = Json { ignoreUnknownKeys = true }

/** Retain the engine across takes in practice mode and release it on disposal. */
@Composable
internal expect fun rememberReciter(): Reciter
