package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.data.listening.RecitationClip
import kotlin.time.Duration

/** What the system's media controls ask of what is heard, the recitation or «الإذاعة». All callbacks run on main. */
internal interface TransportControls {
    /** There is something after and before what is heard, for the buttons of the system. */
    val hasNext: Boolean
    val hasPrevious: Boolean

    fun play()

    fun pause()

    fun next()

    fun previous()

    /** Only asked where the controls were told that the place can be chosen. */
    fun seekTo(place: Duration) = Unit
}

/** System commands and the in-app buttons share one playback cursor. */
internal interface RemoteControls : TransportControls {
    /** The next and the previous surah, or excerpt while one is heard. */
    fun nextSurah()

    fun previousSurah()

    override fun next() = nextSurah()

    override fun previous() = previousSurah()

    /**
     * The file that is heard after the one that ends in [left], for a player that opens it ahead; null when none is, or
     * not surely, and also while it is still being looked up: ask again until the end.
     */
    fun comingUp(left: Duration): RecitationClip?

    /** The file being heard came to a halt that another request may end: the ayah is loaded again. */
    fun startOver()

    /** The system gives a recording that loads in the background no more time. */
    fun giveUpLoading()
}

internal interface PlatformPlayer {
    /** 1 is the recorded pace. The pitch never changes, and setting it while paused starts nothing. */
    var speed: Float

    /**
     * Whether [play] can begin with a clip that is still [arriving][RecitationClip.arriving]. Android's MediaPlayer
     * cannot be relied on for it: it reads the last bytes of an MP3 without a tag at its start before it is prepared,
     * and reports a source that broke off as heard to its end.
     */
    val playsArriving: Boolean get() = false

    /** [surah] gives the system's media controls the surah's artwork, see [SurahArtworks]. */
    fun prepare(
        title: String,
        artist: String,
        surah: Int,
    )

    /**
     * Plays [clip] from its start. At its end the player calls [onEnded] and pauses, unless [onEnded] carried the
     * voice on with [continueTo]. [onError] is told why when the clip is not to blame, and null when it failed to
     * load or play.
     */
    fun play(
        clip: RecitationClip,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: (PlaybackFailure?) -> Unit,
    )

    /**
     * Call from an [onEnded]: when [clip] starts where the one just heard ends, in the same file, the voice goes on
     * into it with no gap and this returns true. Otherwise nothing changes and the caller plays [clip] itself.
     */
    fun continueTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean

    /**
     * Call from an [onEnded], or any time once the voice was heard: when [clip] is in the file in the player, the voice
     * goes to its start, back or ahead, without loading the file again, and this returns true; [play]'s `onStarted` is
     * called once it is heard, or only for the last of several that follow each other faster. Otherwise nothing changes
     * and the caller plays [clip] itself.
     */
    fun goBackTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean

    fun pause()

    fun resume()

    /** Paused, tells the system's controls that the voice goes on at [clip] of the same file: [goBackTo] takes it there. */
    fun waitAt(
        clip: RecitationClip,
        title: String,
    )

    fun stop()
}

/** How far apart two stretches of one file may be and still be heard as one: Quran.com leaves short gaps. */
internal const val CONTINUOUS_MILLIS = 1_000L

internal fun RecitationClip.follows(previous: RecitationClip): Boolean {
    val end = previous.end ?: return false
    return source == previous.source && start in end - CONTINUOUS_MILLIS..end + CONTINUOUS_MILLIS
}

internal expect fun createPlatformPlayer(remote: RemoteControls): PlatformPlayer
