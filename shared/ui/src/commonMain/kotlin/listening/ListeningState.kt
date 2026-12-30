package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters

// Each preset is named after exactly the number of minutes it represents.
@Suppress("MagicNumber")
internal enum class SleepTimer(
    val minutes: Int = 0,
) {
    OFF,
    END_SURAH,
    MINUTES_15(15),
    MINUTES_30(30),
    MINUTES_60(60),
}

/**
 * The recitation speed is a percentage of the recorded pace, from half to three times it in steps of five: fine
 * enough for «١٫٣٥×», and a whole number that a saved preference and a slider position read the same way.
 */
internal const val NORMAL_SPEED = 100
internal const val MIN_SPEED = 50
internal const val MAX_SPEED = 300
internal const val SPEED_STEP = 5

/** The paces most readers come back to, one tap away under the slider. */
internal val quickSpeeds = listOf(75, NORMAL_SPEED, 150, 200)

/** A speed the controls can show and reach: in range and on a step. A saved value that is not falls back to ١×. */
internal fun isRecitationSpeed(percent: Int) = percent in MIN_SPEED..MAX_SPEED && percent % SPEED_STEP == 0

/** [percent] moved by [steps] steps, held within the range. */
internal fun steppedSpeed(
    percent: Int,
    steps: Int,
) = (percent + steps * SPEED_STEP).coerceIn(MIN_SPEED, MAX_SPEED)

/**
 * The scene behind the listening screen, saved by name. A name that is no longer here (the former aurora and dunes)
 * falls back to [SURAH].
 */
internal enum class ListeningBackground { SURAH, SKY, PATTERN, INK }

/** What a reciter has on the device and what is on its way there, surah by surah. */
internal data class DownloadState(
    /** The ayahs on the device, by surah; a surah with none is left out. */
    val saved: Map<Int, Int> = emptyMap(),
    /** The surahs to download, in their order: the first is under way and the others wait for it. */
    val queue: List<Int> = emptyList(),
    /** How much of the first surah of [queue] has arrived, from 0 to 1. */
    val progress: Float = 0f,
    /**
     * The surahs asked for by name since the queue was last empty, the finished ones included. The others in [queue]
     * are there because the whole recitation was asked for.
     */
    val picked: Set<Int> = emptySet(),
    /** The whole recitation was asked for, not only [picked]. */
    val whole: Boolean = false,
    val failed: Boolean = false,
    /** The surahs the last failure left undone, for their rows. */
    val failedSurahs: Set<Int> = emptySet(),
    /** The last removal failed: told apart from [failed], whose advice (connection, space) does not fit a removal. */
    val removalFailed: Boolean = false,
    /** Every ayah the voice recorded, fewer than the mushaf's for one with only some of the surahs. */
    val total: Int = TOTAL_AYAHS,
) {
    /** Ayahs on the device. */
    val count: Int = saved.values.sum()

    /** All the voice recorded is on the device. */
    val complete: Boolean get() = count >= total

    /** Surahs on the device from their first ayah to their last. */
    val surahs: Int = saved.keys.count(::has)

    val active: Boolean get() = queue.isNotEmpty()

    /** Every ayah of [surah] is on the device. */
    fun has(surah: Int): Boolean = saved[surah] == ayahsOf(surah)

    /** How far what was asked for has got: the whole recitation, or the surahs picked. */
    val percent: Int
        get() {
            if (whole) {
                // A long surah counts as it arrives, and one stopped midway before is not counted down first.
                val first = queue.firstOrNull()
                val arriving = first?.let { (progress * ayahsOf(it)).toInt() - (saved[it] ?: 0) } ?: 0
                return ((count + arriving.coerceAtLeast(0)) * PERCENT / total).coerceIn(0, PERCENT - 1)
            }
            val total = picked.sumOf(::ayahsOf)
            val left = queue.sumOf(::ayahsOf) - progress * (queue.firstOrNull()?.let(::ayahsOf) ?: 0)
            return if (total == 0) 0 else ((total - left) * PERCENT / total).toInt().coerceIn(0, PERCENT - 1)
        }
}

private fun ayahsOf(surah: Int) = Surahs.all[surah - 1].ayahCount

private const val PERCENT = 100

/** Why the voice could not start or go on: each needs its own words where the listener cannot look into it. */
internal enum class PlaybackFailure {
    /** The recording could not be fetched or streamed: the connection as a rule, a full disk now and then. */
    CONNECTION,

    /** The system refused the speaker: a call, or an app that shares it with nobody. */
    BUSY,

    /** The voice would not start or go on, for a reason that is neither. */
    PLAYBACK,
}

/** Where in an excerpt the voice is: which of its marks, for an ayah may be recited more than once. */
internal data class ExcerptPlace(
    val excerpt: Excerpt,
    val mark: Int = 0,
) {
    val key: AyahKey get() = excerpt.key(mark)
}

internal data class ListeningState(
    val ready: Boolean = false,
    /** A recitation was started and not closed yet, even while paused: the reader shows its controls. */
    val active: Boolean = false,
    /** The ayah being heard, of the surah or of [excerpt]. */
    val key: AyahKey = AyahKey(1, 1),
    /** The voice the reader chose, also while an [excerpt] of someone else is heard: [voice] is who that is. */
    val reciter: Reciter = Reciters.all.first(),
    /** The selected recitation being heard, for as long as it is; the reader's own place waits behind it. */
    val excerpt: ExcerptPlace? = null,
    /** The surah left for the [excerpt], see [ownSurah]. */
    val left: Int? = null,
    val playing: Boolean = false,
    val loading: Boolean = false,
    /** Why the voice stopped by itself, until the next attempt. */
    val failure: PlaybackFailure? = null,
    /** In percent, see [isRecitationSpeed]. */
    val speed: Int = NORMAL_SPEED,
    val timer: SleepTimer = SleepTimer.OFF,
    val shuffle: ListeningShuffle = ListeningShuffle.OFF,
    /** What is heard again and again; the voice stops after it. */
    val repeat: ListeningRepeat? = null,
    /** The repeat that was completed and stopped the voice, until the reader is told or goes on. */
    val repeated: ListeningRepeat? = null,
    val background: ListeningBackground = ListeningBackground.SURAH,
    val sky: Float = 0f,
    val downloads: Map<Reciter, DownloadState> = emptyMap(),
    val favorites: ListeningFavorites = ListeningFavorites(),
) {
    /** The voice is heard now, not only asked for: [playing] is already true while its recording loads. */
    val heard: Boolean get() = playing && !loading

    val failed: Boolean get() = failure != null

    /** Who is heard, in one line. */
    val voice: String get() = excerpt?.excerpt?.name ?: reciter.name

    /** What the places count in: the surah or the excerpt. */
    val passage: String get() = "${key.surah} ${excerpt?.excerpt?.id.orEmpty()}"

    /** How far the voice is, from 1 to [places]: in ayahs of the surah, or in the marks of the excerpt. */
    val place: Int get() = excerpt?.let { it.mark + 1 } ?: key.ayah
    val places: Int get() = excerpt?.excerpt?.marks?.size ?: key.surahInfo.ayahCount

    /** The places the steps and the slider reach: a passage that is repeated keeps them in it, a single ayah does not. */
    val reach: IntRange
        get() = repeat?.takeIf { it.scope != RepeatScope.AYAH }?.within(key.surah) ?: 1..places

    /** The ayahs still to come. One an excerpt goes back to is still one. */
    val ayahsLeft: Int
        get() {
            val marks = excerpt?.excerpt?.marks ?: return places - place
            val coming = marks.drop(place).map { it.ayah }
            return (coming.toSet() - key.ayah).size
        }

    /** The surah of the reader's own recitation, which another voice would go on with. */
    val ownSurah: Int get() = left ?: key.surah

    /** The ayah recited at [place], for a slider that shows where it leads. */
    fun ayahAt(place: Int): Int = excerpt?.excerpt?.let { it.key(place - 1).ayah } ?: place

    val hasNext: Boolean
        get() =
            when {
                excerpt != null -> Excerpts.after(excerpt.excerpt) != null
                else -> shuffle != ListeningShuffle.OFF || reciter.surahAfter(key.surah) != null
            }

    val hasPrevious: Boolean
        get() =
            when {
                excerpt != null -> Excerpts.before(excerpt.excerpt) != null
                else -> shuffle != ListeningShuffle.OFF || reciter.surahBefore(key.surah) != null
            }

    fun download(reciter: Reciter): DownloadState = downloads[reciter] ?: DownloadState(total = reciter.ayahCount)
}
