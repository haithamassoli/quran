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

// MediaPlayer has no file that outlives it.
internal actual fun wordAudioPlayers(): WordAudioPlayers =
    object : WordAudioPlayers {
        override fun create() = createWordAudioPlayer()

        override fun release() = Unit
    }

/**
 * [WordAudioPlayer] over one reused [MediaPlayer]. `prepareAsync` keeps the network fetch off the main thread;
 * the listeners run on the main looper because the player is created on the main thread (from a tap). A stretch of
 * a longer file seeks to its start and is watched for its end, since MediaPlayer has no stop point of its own.
 */
private class MediaPlayerWordAudioPlayer : WordAudioPlayer {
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
        val player = player ?: newPlayer().also { player = it }
        // reset() is legal in every state, including Error, and drops a pending prepareAsync.
        player.reset()
        currentUrl = source
        mutableState.value = PlaybackState.LOADING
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
        main.removeCallbacks(watch)
        player?.release()
        player = null
        currentUrl = null
        mutableState.value = PlaybackState.IDLE
    }

    private fun stop() {
        main.removeCallbacks(watch)
        player?.reset()
        mutableState.value = PlaybackState.IDLE
    }

    private fun fail() {
        main.removeCallbacks(watch)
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
                main.removeCallbacks(watch)
                mutableState.value = PlaybackState.IDLE
            }
            // Returning true marks the error handled, so the completion listener does not also fire.
            setOnErrorListener { _, _, _ ->
                fail()
                true
            }
        }

    private fun begin(audio: MediaPlayer) {
        audio.start()
        mutableState.value = PlaybackState.PLAYING
        if (end != null) main.post(watch)
    }

    private companion object {
        const val WATCH_MILLIS = 40L
    }
}
