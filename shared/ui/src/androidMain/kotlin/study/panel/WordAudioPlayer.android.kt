package com.haithamassoli.aywabayan.ui.study.panel

import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.haithamassoli.aywabayan.ui.listening.speechAttributes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

internal actual fun createWordAudioPlayer(): WordAudioPlayer = MediaPlayerWordAudioPlayer()

/**
 * One player for all clips: MediaPlayer has no file that outlives it. Prepared anew for each repetition of an ayah, it
 * fetched some 20 MB of the surah file each time.
 */
internal actual fun wordAudioPlayers(): WordAudioPlayers =
    object : WordAudioPlayers {
        private val player = MediaPlayerWordAudioPlayer(isKept = true)

        override fun create() = player

        // It would hold its connection.
        override fun pause() = player.letGo()

        override fun release() = player.letGo()
    }

/**
 * [WordAudioPlayer] over one reused [MediaPlayer]. `prepareAsync` keeps the network fetch off the main thread;
 * the listeners run on the main looper because the player is created on the main thread (from a tap). A stretch of
 * a longer file seeks to its start and is watched for its end, since MediaPlayer has no stop point of its own.
 *
 * One that [isKept] stays prepared after a clip, until [letGo]: the next clip of the same file is only a seek. Its
 * connection may be lost by then, so after an error there the file is opened anew, and the clip starts over.
 */
private class MediaPlayerWordAudioPlayer(
    private val isKept: Boolean = false,
) : WordAudioPlayer {
    /** Prepared with the file at [currentUrl], and silent. */
    private var isResting = false

    /** What sounds now is a clip of the file the player was prepared with for an earlier one. */
    private var isAgain = false

    private val mutableState = MutableStateFlow(PlaybackState.IDLE)
    override val state: StateFlow<PlaybackState> = mutableState.asStateFlow()

    private var player: MediaPlayer? = null
    private var currentUrl: String? = null
    private var start = 0L
    private var end: Long? = null

    // Before it is prepared MediaPlayer has no duration and reports an error instead.
    override val progress: Float
        get() {
            val player = player?.takeIf { mutableState.value == PlaybackState.PLAYING } ?: return 0f
            return heardShare(player.currentPosition.toLong(), start, end ?: player.duration.toLong())
        }
    private val main = Handler(Looper.getMainLooper())
    private val watch =
        object : Runnable {
            override fun run() {
                val limit = end
                val position =
                    try {
                        player?.currentPosition
                    } catch (_: IllegalStateException) {
                        null
                    }
                if (limit == null || position == null) return
                if (position >= limit) stop() else main.postDelayed(this, WATCH_MILLIS)
            }
        }

    override fun toggle(url: String) {
        if (mutableState.value.active && url == currentUrl) stop() else play(url, 0, null)
    }

    override fun play(
        source: String,
        start: Long,
        end: Long?,
    ) {
        this.start = start
        this.end = end
        isAgain = isResting && source == currentUrl
        isResting = false
        currentUrl = source
        mutableState.value = PlaybackState.LOADING
        if (!isAgain || !seekAgain()) open(source)
    }

    /** False when the player has failed since, and its error is still on the way: [open] drops that. */
    private fun seekAgain(): Boolean =
        try {
            player?.seekTo(start, MediaPlayer.SEEK_CLOSEST)
            true
        } catch (_: IllegalStateException) {
            isAgain = false
            false
        }

    private fun open(source: String) {
        val player = player ?: newPlayer().also { player = it }
        // reset() is legal in every state, including Error, and drops a pending prepareAsync.
        player.reset()
        try {
            player.setDataSource(source)
            player.prepareAsync()
        } catch (e: IOException) {
            fail()
        } catch (e: IllegalStateException) {
            fail()
        } catch (e: IllegalArgumentException) {
            fail()
        }
    }

    override fun release() {
        // Not by the state: a file opened anew in the middle of a clip is not prepared yet.
        if (isKept && player?.isPlaying == true) stop()
        if (!isResting) letGo()
    }

    fun letGo() {
        isResting = false
        main.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        currentUrl = null
        mutableState.value = PlaybackState.IDLE
    }

    private fun stop() {
        main.removeCallbacksAndMessages(null)
        isResting = isKept
        if (isKept) player?.pause() else player?.reset()
        mutableState.value = PlaybackState.IDLE
    }

    private fun fail() {
        isResting = false
        main.removeCallbacksAndMessages(null)
        player?.reset()
        mutableState.value = PlaybackState.FAILED
    }

    private fun newPlayer(): MediaPlayer =
        MediaPlayer().apply {
            setAudioAttributes(speechAttributes())
            setOnPreparedListener {
                if (start > 0) it.seekTo(start, MediaPlayer.SEEK_CLOSEST) else begin(it)
            }
            setOnSeekCompleteListener { if (!it.isPlaying) begin(it) }
            setOnCompletionListener {
                main.removeCallbacksAndMessages(null)
                isResting = isKept
                mutableState.value = PlaybackState.IDLE
            }
            // Returning true marks the error handled, so the completion listener does not also fire.
            setOnErrorListener { _, _, _ ->
                // At rest it still reads ahead. Opened anew now, the file would sound while the reader repeats the ayah.
                if (isResting) letGo() else startOver()
                true
            }
        }

    /** After an error in a clip. */
    private fun startOver() {
        main.removeCallbacksAndMessages(null)
        val source = currentUrl?.takeIf { isAgain } ?: return fail()
        isAgain = false
        // The session already hears this clip, and would wait for it far longer.
        main.postDelayed(::fail, REOPENING_MILLIS)
        open(source)
    }

    private fun begin(audio: MediaPlayer) {
        main.removeCallbacksAndMessages(null)
        audio.start()
        mutableState.value = PlaybackState.PLAYING
        if (end != null) main.post(watch)
    }

    private companion object {
        const val WATCH_MILLIS = 40L

        /** As long as the session waits for a clip to begin. */
        const val REOPENING_MILLIS = 25_000L
    }
}
