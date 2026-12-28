package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.panel.createWordAudioPlayer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** The device's sound for as long as a session plays, through the silences between its ayahs too. */
internal interface SoundHold {
    /**
     * @param lost another sound took it (a call, an alarm, another app), or the headphones went: the voice must not
     *   move to the speaker.
     * @return false when it is not to be had now, as during a call.
     */
    fun take(lost: () -> Unit): Boolean

    /** Safe to call when nothing is held. */
    fun release()
}

@Composable
internal expect fun rememberSoundHold(): SoundHold

/**
 * Plays [session] while the app is on screen: leaving the app or the reader pauses it, and closing it ends it. So does
 * whatever else sounds, and it goes on only when the reader says so. The recitation of the reader and this one never
 * sound at once: this one pauses it, and is paused when it plays again, by a button of the headphones for one.
 */
@Composable
internal fun ListenSound(session: ListenSession) {
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { session.paused = true }
    DisposableEffect(session) { onDispose { session.paused = true } }
    // A stopped activity may not recompose until it becomes visible again. Release the clip on stop itself.
    val owner = LocalLifecycleOwner.current
    val library = koinInject<ListeningLibrary>()
    val recitation = koinInject<ListeningController>()
    val sound = rememberSoundHold()
    LaunchedEffect(session, session.paused, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!session.paused) session.playAlone(recitation, sound, ::createWordAudioPlayer, library::stream)
        }
    }
}

/** Plays while nothing else does: pausing [recitation] at first, and paused itself by the next thing that sounds. */
internal suspend fun ListenSession.playAlone(
    recitation: ListeningController,
    sound: SoundHold,
    create: () -> WordAudioPlayer,
    resolve: suspend (String, AyahKey) -> RecitationClip,
) = coroutineScope {
    // Before the sound is taken: one that lost it only for a while would come back when this one pauses.
    recitation.pause()
    val other =
        launch(start = CoroutineStart.UNDISPATCHED) {
            recitation.state.first { it.playing }
            paused = true
        }
    try {
        if (sound.take { paused = true }) play(create, resolve) else paused = true
    } finally {
        sound.release()
        other.cancel()
    }
}
