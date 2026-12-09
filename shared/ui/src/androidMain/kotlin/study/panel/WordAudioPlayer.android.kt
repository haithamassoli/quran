package io.github.haithamassoli44.quran.ui.study.panel

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

internal actual fun createWordAudioPlayer(): WordAudioPlayer = MediaPlayerWordAudioPlayer()

/**
 * [WordAudioPlayer] over one reused [MediaPlayer]. `prepareAsync` keeps the network fetch off the main thread;
 * the listeners run on the main looper because the player is created on the main thread (from a tap).
 */
private class MediaPlayerWordAudioPlayer : WordAudioPlayer {
    private val mutableState = MutableStateFlow(PlaybackState.IDLE)
    override val state: StateFlow<PlaybackState> = mutableState.asStateFlow()

    private var player: MediaPlayer? = null
    private var currentUrl: String? = null

    override fun toggle(url: String) {
        val busy = mutableState.value == PlaybackState.LOADING || mutableState.value == PlaybackState.PLAYING
        if (busy && url == currentUrl) stop() else play(url)
    }

    override fun release() {
        player?.release()
        player = null
        currentUrl = null
        mutableState.value = PlaybackState.IDLE
    }

    private fun play(url: String) {
        val player = player ?: newPlayer().also { player = it }
        // reset() is legal in every state, including Error, and drops a pending prepareAsync.
        player.reset()
        currentUrl = url
        mutableState.value = PlaybackState.LOADING
        try {
            player.setDataSource(url)
            player.prepareAsync()
        } catch (e: IOException) {
            fail()
        } catch (e: IllegalStateException) {
            fail()
        } catch (e: IllegalArgumentException) {
            fail()
        }
    }

    private fun stop() {
        player?.reset()
        mutableState.value = PlaybackState.IDLE
    }

    private fun fail() {
        player?.reset()
        mutableState.value = PlaybackState.FAILED
    }

    private fun newPlayer(): MediaPlayer =
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            setOnPreparedListener {
                it.start()
                mutableState.value = PlaybackState.PLAYING
            }
            setOnCompletionListener { mutableState.value = PlaybackState.IDLE }
            // Returning true marks the error handled, so the completion listener does not also fire.
            setOnErrorListener { _, _, _ ->
                fail()
                true
            }
        }
}
