package com.haithamassoli.aywabayan.ui.reader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@Composable
internal actual fun rememberTakePlayer(path: String): TakePlayer {
    val context = LocalContext.current.applicationContext
    val player = remember(path) { AndroidTakePlayer(context, path) }
    DisposableEffect(player) { onDispose(player::release) }
    return player
}

/**
 * The voice is the reader's own: it stops for any other sound, and when the headphones go, rather than move to the
 * speaker. It does not go on by itself afterwards.
 */
private class AndroidTakePlayer(
    private val context: Context,
    path: String,
) : TakePlayer {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ if (it < 0) pause() }, Handler(Looper.getMainLooper()))
            .build()
    private val headphones =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pause()
            }
        }

    init {
        ContextCompat.registerReceiver(
            context,
            headphones,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /** Prepared at once: the file is short and local. `null` when it does not play. */
    private var player: MediaPlayer? =
        MediaPlayer().run {
            setAudioAttributes(attributes)
            setOnCompletionListener { audio.abandonAudioFocusRequest(focus) }
            try {
                setDataSource(path)
                prepare()
                this
            } catch (_: IOException) {
                release()
                null
            }
        }

    override val duration = player?.duration?.toLong() ?: 0
    override val position get() = player?.currentPosition?.toLong() ?: 0
    override val playing get() = player?.isPlaying == true

    // After its end MediaPlayer starts over by itself.
    override fun play() {
        if (audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) player?.start()
    }

    override fun pause() {
        if (playing) player?.pause()
        audio.abandonAudioFocusRequest(focus)
    }

    override fun seek(position: Long) {
        player?.seekTo(position, MediaPlayer.SEEK_CLOSEST)
    }

    fun release() {
        context.unregisterReceiver(headphones)
        audio.abandonAudioFocusRequest(focus)
        player?.release()
        player = null
    }
}

@Composable
internal actual fun rememberTakeSaver(): TakeSaver {
    val context = LocalContext.current.applicationContext
    val saver = remember(context) { AndroidTakeSaver(context) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")) { saver.chosen(it) }
    SideEffect { saver.choose = picker::launch }
    return remember(saver) { saver::save }
}

private class AndroidTakeSaver(
    private val context: Context,
) {
    var choose: (fileName: String) -> Unit = {}
    private var pending: CompletableDeferred<Uri?>? = null

    fun chosen(target: Uri?) {
        pending?.complete(target)
        pending = null
    }

    suspend fun save(
        path: String,
        fileName: String,
    ): Boolean? {
        val answer = CompletableDeferred<Uri?>()
        pending?.complete(null)
        pending = answer
        choose(fileName)
        val target = answer.await() ?: return null
        return withContext(Dispatchers.IO) { copy(File(path), target) }
    }

    private fun copy(
        source: File,
        target: Uri,
    ): Boolean =
        try {
            // The source first: once open it can be read to its end, even if the review closes meanwhile.
            source.inputStream().use { input ->
                val output = context.contentResolver.openOutputStream(target)
                (output ?: throw IOException("No stream for the file")).use { input.copyTo(it) }
            }
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            // The provider took its permission back.
            false
        }
}
