package com.haithamassoli.aywabayan.ui.study.panel

import kotlinx.coroutines.flow.StateFlow

/** What the word sheet's play button shows. */
internal enum class PlaybackState {
    IDLE,

    /** Buffering the stream; shown as a spinner because word audio comes from the network. */
    LOADING,
    PLAYING,

    /** The last attempt failed (offline, server error); the button offers to try again. */
    FAILED,
    ;

    /** Whether the clip plays or is about to: a tap stops it. */
    val active: Boolean get() = this == LOADING || this == PLAYING
}

/**
 * Streams the recitation of single words ([com.haithamassoli.aywabayan.core.study.WordStudy.audioUrl]).
 * Word clips are a second long, so there is no seeking or pausing: a tap plays the clip, a second tap stops it.
 *
 * Instances hold a native player and must be [release]d; [StudyPanelViewModel] does that when the sheet closes.
 * Platform players are created lazily on the first [toggle], so constructing one is cheap and safe in tests.
 */
internal interface WordAudioPlayer {
    val state: StateFlow<PlaybackState>

    /** Plays [url], or stops when [url] is already loading or playing. */
    fun toggle(url: String)

    /**
     * Plays [source], a local path or an HTTPS address, from [start] to [end] in milliseconds, or to its end when
     * [end] is null: one ayah of a surah file.
     */
    fun play(
        source: String,
        start: Long,
        end: Long?,
    )

    /** Stops playback and frees the native player. The instance must not be used afterwards. */
    fun release()
}

/** The platform's streaming player: `MediaPlayer` on Android, `AVPlayer` on iOS. */
internal expect fun createWordAudioPlayer(): WordAudioPlayer
