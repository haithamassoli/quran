package com.haithamassoli.aywabayan.ui.listening

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.PlaybackState
import android.os.PowerManager
import androidx.core.content.ContextCompat
import org.koin.core.context.GlobalContext
import java.io.IOException

internal actual fun createPlatformPlayer(remote: RemoteControls): PlatformPlayer =
    AndroidPlayer(GlobalContext.get().get<Context>().applicationContext, remote)

/** The application owns the player. Recreating the activity must not cut a verse or replace the system session. */
private class AndroidPlayer(
    private val context: Context,
    private val remote: RemoteControls,
) : PlatformPlayer {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener { if (it < 0) remote.pause() }
            .build()
    private val headphones =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) remote.pause()
            }
        }

    // MediaPlayer holds its own lock only during playback. Bridge the network and decoder gap between ayahs,
    // with a timeout in case a cancelled or stalled request never reaches play().
    private val buffering =
        context
            .getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AyWaBayan:buffering")
            .apply { setReferenceCounted(false) }
    private var session: AndroidSession? = null
    private var clip: MediaPlayer? = null
    private var failure: (() -> Unit)? = null

    override var speed = 1f
        set(value) {
            field = value
            // A paused MediaPlayer takes a new speed for an order to play: start() applies it then.
            val player = clip?.takeIf { it.isPlaying } ?: return
            applySpeed(player)
            session?.publish(PlaybackState.STATE_PLAYING, player, speed)
        }

    override fun prepare(
        title: String,
        artist: String,
    ) {
        buffering.acquire(BUFFER_TIMEOUT_MILLIS)
        clip?.release()
        clip = null
        failure = null
        if (session == null) {
            ContextCompat.registerReceiver(
                context,
                headphones,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            session = AndroidSession(context, remote)
        }
        session?.prepare(title, artist)
    }

    override fun play(
        path: String,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: () -> Unit,
    ) {
        failure = onError
        val player = MediaPlayer()
        clip = player
        player.setAudioAttributes(attributes)
        player.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        player.setOnErrorListener { source, _, _ ->
            if (source === clip) onError()
            true
        }
        player.setOnCompletionListener {
            if (it === clip) onEnded()
        }
        player.setOnPreparedListener {
            if (it === clip) start(it, onStarted)
        }
        try {
            player.setDataSource(path)
            player.prepareAsync()
        } catch (_: IOException) {
            onError()
        } catch (_: IllegalArgumentException) {
            onError()
        } catch (_: IllegalStateException) {
            onError()
        }
    }

    override fun pause() {
        val player = clip
        if (player?.isPlaying == true) player.pause()
        if (buffering.isHeld) buffering.release()
        audio.abandonAudioFocusRequest(focus)
        session?.publish(PlaybackState.STATE_PAUSED, player)
    }

    override fun resume() {
        clip?.let { start(it) {} }
    }

    override fun stop() {
        if (buffering.isHeld) buffering.release()
        clip?.release()
        clip = null
        failure = null
        audio.abandonAudioFocusRequest(focus)
        if (session != null) context.unregisterReceiver(headphones)
        session?.close()
        session = null
    }

    private fun start(
        player: MediaPlayer,
        onStarted: () -> Unit,
    ) {
        // Android 15+ grants focus in the background only once startForeground has actually run.
        session?.whenForeground { ready ->
            if (player !== clip) return@whenForeground
            val started =
                try {
                    val granted = ready && audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                    if (granted) {
                        player.start()
                        applySpeed(player)
                    }
                    granted
                } catch (_: IllegalStateException) {
                    false
                }
            if (buffering.isHeld) buffering.release()
            if (started) {
                session?.publish(PlaybackState.STATE_PLAYING, player, speed)
                onStarted()
            } else {
                failure?.invoke()
            }
        }
    }

    private fun applySpeed(player: MediaPlayer) {
        try {
            if (player.playbackParams.speed == speed) return
            player.playbackParams = PlaybackParams().setSpeed(speed).setPitch(1f)
        } catch (_: IllegalArgumentException) {
            // An audio output that cannot stretch the sound keeps reciting at the pace it has.
        } catch (_: IllegalStateException) {
            // Some of them report it this way.
        }
    }

    private companion object {
        const val BUFFER_TIMEOUT_MILLIS = 100_000L
    }
}
