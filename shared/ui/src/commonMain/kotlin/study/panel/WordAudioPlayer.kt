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

    /** How much of what [play] was given has been heard, from 0 to 1; 0 until it sounds. Asked, not told of. */
    val progress: Float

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

/** The share of the stretch from [start] to [end] heard at [position], in milliseconds. An unknown end is 0 or less. */
internal fun heardShare(
    position: Long,
    start: Long,
    end: Long,
): Float = if (end <= start) 0f else ((position - start).toFloat() / (end - start)).coerceIn(0f, 1f)

/** The platform's streaming player: `MediaPlayer` on Android, `AVPlayer` on iOS. */
internal expect fun createWordAudioPlayer(): WordAudioPlayer

/**
 * Makes the players of clips that follow one another, which are often stretches of one file: what one player read of it
 * serves the next where the platform can.
 */
internal expect fun wordAudioPlayers(): WordAudioPlayers

internal interface WordAudioPlayers {
    fun create(): WordAudioPlayer

    /** The reader paused or left the app: what costs the device something while nothing sounds is let go. */
    fun pause()

    /** Lets go of what was read: no clip follows. */
    fun release()
}
