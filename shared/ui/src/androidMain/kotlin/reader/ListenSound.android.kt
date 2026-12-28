package com.haithamassoli.aywabayan.ui.reader

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.haithamassoli.aywabayan.ui.listening.HeadphonesWatch
import com.haithamassoli.aywabayan.ui.listening.speechAttributes

@Composable
internal actual fun rememberSoundHold(): SoundHold {
    val context = LocalContext.current.applicationContext
    return remember(context) { AndroidSoundHold(context) }
}

private class AndroidSoundHold(
    context: Context,
) : SoundHold {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var lost: (() -> Unit)? = null
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(speechAttributes())
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ if (it < 0) lost?.invoke() }, Handler(Looper.getMainLooper()))
            .build()
    private val headphones = HeadphonesWatch(context) { lost?.invoke() }

    override fun take(lost: () -> Unit): Boolean {
        release()
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        this.lost = lost
        headphones.start()
        return true
    }

    override fun release() {
        // A receiver that is not registered must not be taken back.
        if (lost == null) return
        lost = null
        headphones.stop()
        audio.abandonAudioFocusRequest(focus)
    }
}
