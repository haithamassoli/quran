package com.haithamassoli.aywabayan.ui.reader

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import com.haithamassoli.aywabayan.ui.designsystem.PendingAnswer
import com.haithamassoli.aywabayan.ui.listening.HeadphonesWatch
import com.haithamassoli.aywabayan.ui.listening.speechAttributes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@Composable
internal actual fun rememberTakeOpener(): TakeOpener {
    val context = LocalContext.current.applicationContext
    return remember(context) { { path -> AndroidTakePlayer(context, preparedPlayer(path)) } }
}

/**
 * A player of the file at [path], `null` when it does not play. Android wants a MediaPlayer made and used on one
 * thread; this is the main one, and the player prepares on its own.
 */
private suspend fun preparedPlayer(path: String): MediaPlayer? {
    // Making one waits for the system's media service, 13 to 24 ms on a Galaxy S23: not in the review's first frame.
    withFrameNanos {}
    val player = MediaPlayer()
    val prepared = CompletableDeferred<Boolean>()
    player.setAudioAttributes(speechAttributes())
    player.setOnPreparedListener { prepared.complete(true) }
    // Told as handled only here: a player that fails later on is one that came to its end.
    player.setOnErrorListener { _, _, _ -> prepared.complete(false) }
    var plays = false
    try {
        player.setDataSource(path)
        player.prepareAsync()
        plays = prepared.await()
    } catch (_: IOException) {
        // No such file, or not a recording: as one that cannot be prepared.
    } finally {
        if (!plays) player.release()
    }
    return player.takeIf { plays }
}

/**
 * The voice is the reader's own: it stops for any other sound, and when the headphones go, rather than move to the
 * speaker. It does not go on by itself afterwards.
 *
 * @param player prepared; `null` for a file that does not play.
 */
private class AndroidTakePlayer(
    context: Context,
    private var player: MediaPlayer?,
) : TakePlayer {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(speechAttributes())
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ if (it < 0) pause() }, Handler(Looper.getMainLooper()))
            .build()
    private val headphones = HeadphonesWatch(context) { pause() }

    init {
        player?.setOnCompletionListener { audio.abandonAudioFocusRequest(focus) }
        headphones.start()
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

    override fun release() {
        headphones.stop()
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
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4"), saver.chosen::answer)
    SideEffect { saver.choose = picker::launch }
    return remember(saver) { saver::save }
}

private class AndroidTakeSaver(
    private val context: Context,
) {
    var choose: (fileName: String) -> Unit = {}
    val chosen = PendingAnswer<Uri?>(null)

    suspend fun save(
        path: String,
        fileName: String,
    ): Boolean? {
        val target = chosen.ask { choose(fileName) } ?: return null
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
