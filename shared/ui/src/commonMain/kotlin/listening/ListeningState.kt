package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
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

/** In percent of the recorded pace. Neither platform keeps the voice clear far outside this range. */
internal val recitationSpeeds = listOf(75, NORMAL_SPEED, 125, 150, 175, 200)

internal const val NORMAL_SPEED = 100

/**
 * The scene behind the listening screen, saved by name. A name that is no longer here (the former aurora and dunes)
 * falls back to [SURAH].
 */
internal enum class ListeningBackground { SURAH, SKY, PATTERN, INK }

internal data class DownloadState(
    val count: Int = 0,
    val active: Boolean = false,
    val failed: Boolean = false,
)

internal data class ListeningState(
    val ready: Boolean = false,
    /** A recitation was started and not closed yet, even while paused: the reader shows its controls. */
    val active: Boolean = false,
    val key: AyahKey = AyahKey(1, 1),
    val reciter: Reciter = Reciters.all.first(),
    val playing: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
    /** One of [recitationSpeeds]. */
    val speed: Int = NORMAL_SPEED,
    val timer: SleepTimer = SleepTimer.OFF,
    val background: ListeningBackground = ListeningBackground.SURAH,
    val sky: Float = 0f,
    val downloads: Map<Reciter, DownloadState> = emptyMap(),
)
