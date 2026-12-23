package com.haithamassoli.aywabayan.ui.reader

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@Composable
internal actual fun rememberTakePlayer(path: String): TakePlayer {
    val player = remember(path) { AndroidTakePlayer(path) }
    DisposableEffect(player) { onDispose(player::release) }
    return player
}

private class AndroidTakePlayer(
    path: String,
) : TakePlayer {
    /** Prepared at once: the file is short and local. `null` when it does not play. */
    private var player: MediaPlayer? =
        MediaPlayer().run {
            setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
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
        player?.start()
    }

    override fun pause() {
        if (playing) player?.pause()
    }

    override fun seek(position: Long) {
        player?.seekTo(position, MediaPlayer.SEEK_CLOSEST)
    }

    fun release() {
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
            val output = context.contentResolver.openOutputStream(target) ?: throw IOException("No stream for the file")
            output.use { source.inputStream().use { input -> input.copyTo(it) } }
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            // The provider took its permission back.
            false
        }
}
