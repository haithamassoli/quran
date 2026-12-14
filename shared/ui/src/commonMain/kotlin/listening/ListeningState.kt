package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey

internal enum class Reciter(
    val id: String,
) {
    HUSARY("husary"),
    MINSHAWI("minshawi"),
    ALAFASY("alafasy"),
    ABDULBASIT("abdulbasit"),
    SUDAIS("sudais"),
    SHURAYM("shuraym"),
}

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

internal enum class ListeningBackground { SKY, AURORA, DUNES, INK }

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
    val reciter: Reciter = Reciter.HUSARY,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val timer: SleepTimer = SleepTimer.OFF,
    val background: ListeningBackground = ListeningBackground.SKY,
    val sky: Float = 0f,
    val downloads: Map<Reciter, DownloadState> = emptyMap(),
)
