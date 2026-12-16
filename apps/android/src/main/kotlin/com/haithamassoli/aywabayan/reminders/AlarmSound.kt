package com.haithamassoli.aywabayan.reminders

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.IOException

/**
 * Plays the clip of a reminder meant for a silenced phone, at alarm volume. A notification channel can carry an alarm
 * sound, and stock Android plays it in silent and vibrate mode, but Samsung's One UI drops it there: the system reports
 * the sound as played and no player ever starts. A player of the app's own is heard on every phone, as long as Android
 * 17 sees the app in the foreground: [ReminderSoundService] keeps it there while a reminder plays.
 *
 * Everything runs on the main thread. One clip plays at a time; a newer reminder replaces it, as the system would.
 */
internal object AlarmSound {
    /** Longer than every bundled clip (the Wasilah, 29 s) and well inside the minute a broadcast receiver may take. */
    private const val LIMIT_MS = 40_000L
    private const val TAG = "AlarmSound"

    private class Playing(
        val player: MediaPlayer,
        val audio: AudioManager,
        val focus: AudioFocusRequest,
    )

    private val main = Handler(Looper.getMainLooper())
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    private val timeout = Runnable { stop() }
    private var current: Playing? = null
    private val waiting = mutableListOf<() -> Unit>()

    fun play(
        context: Context,
        uri: Uri,
    ) {
        val app = context.applicationContext
        main.post { start(app, uri) }
    }

    /**
     * Calls [done] once no clip plays. A receiver finishes through it: finishing releases the alarm's wake lock and lets
     * the system freeze the process, which would cut the clip short.
     */
    fun whenQuiet(done: () -> Unit) {
        main.post { if (current == null) done() else waiting += done }
    }

    private fun start(
        context: Context,
        uri: Uri,
    ) {
        release()
        val audio = context.getSystemService(AudioManager::class.java)
        // In a call the system plays a short tone for a notification instead. Keep the clip out of the call.
        if (audio.mode != AudioManager.MODE_NORMAL) return stop()
        val focus =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .build()
        val player = MediaPlayer()
        current = Playing(player, audio, focus)
        player.setAudioAttributes(attributes)
        player.setOnPreparedListener {
            audio.requestAudioFocus(focus)
            it.start()
        }
        player.setOnCompletionListener { stop() }
        player.setOnErrorListener { _, what, extra ->
            Log.w(TAG, "Could not play $uri: $what/$extra")
            stop()
            true
        }
        try {
            player.setDataSource(context, uri)
            player.prepareAsync()
            main.postDelayed(timeout, LIMIT_MS)
        } catch (e: IOException) {
            Log.w(TAG, "Could not open $uri", e)
            stop()
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Could not open $uri", e)
            stop()
        }
    }

    private fun release() {
        main.removeCallbacks(timeout)
        current?.let {
            it.player.release()
            it.audio.abandonAudioFocusRequest(it.focus)
        }
        current = null
    }

    private fun stop() {
        release()
        waiting.forEach { it() }
        waiting.clear()
    }
}
