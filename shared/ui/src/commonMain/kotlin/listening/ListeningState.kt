package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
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
) {
    /** Ayahs on the device. */
    val count: Int = saved.values.sum()

    /** Every ayah of the mushaf is on the device. */
    val complete: Boolean get() = count >= TOTAL_AYAHS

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
                return ((count + arriving.coerceAtLeast(0)) * PERCENT / TOTAL_AYAHS).coerceIn(0, PERCENT - 1)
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

internal data class ListeningState(
    val ready: Boolean = false,
    /** A recitation was started and not closed yet, even while paused: the reader shows its controls. */
    val active: Boolean = false,
    val key: AyahKey = AyahKey(1, 1),
    val reciter: Reciter = Reciters.all.first(),
    val playing: Boolean = false,
    val loading: Boolean = false,
    /** Why the voice stopped by itself, until the next attempt. */
    val failure: PlaybackFailure? = null,
    /** In percent, see [isRecitationSpeed]. */
    val speed: Int = NORMAL_SPEED,
    val timer: SleepTimer = SleepTimer.OFF,
    val shuffle: ListeningShuffle = ListeningShuffle.OFF,
    val background: ListeningBackground = ListeningBackground.SURAH,
    val sky: Float = 0f,
    val downloads: Map<Reciter, DownloadState> = emptyMap(),
) {
    /** The voice is heard now, not only asked for: [playing] is already true while its recording loads. */
    val heard: Boolean get() = playing && !loading

    val failed: Boolean get() = failure != null
}
