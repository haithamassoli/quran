package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.ui.listening.PlaybackTurn
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.panel.wordAudioPlayers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Plays [session] while the app is on screen: leaving the app or the reader pauses it, and closing it ends it. So does
 * whatever else sounds, and it goes on only when the reader says so. The recitation of the reader (or «الإذاعة») and
 * this one never sound at once: this one pauses it, and is paused when it plays again, by a button of the headphones for
 * one.
 */
@Composable
internal fun ListenSound(session: ListenSession) {
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { session.paused = true }
    // A stopped activity may not recompose until it becomes visible again. Release the clip on stop itself.
    val owner = LocalLifecycleOwner.current
    val library = koinInject<ListeningLibrary>()
    val turn = koinInject<PlaybackTurn>()
    val sound = rememberSoundHold()
    val players = remember(session) { wordAudioPlayers() }
    DisposableEffect(session) {
        onDispose {
            session.paused = true
            players.release()
        }
    }
    LaunchedEffect(session, session.paused, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (session.paused) return@repeatOnLifecycle
            try {
                session.playAlone(turn, sound, players::create, library::stream)
            } finally {
                players.pause()
            }
        }
    }
}

/** Plays while nothing else does: pausing who has the [turn] at first, and paused itself by the next one to take it. */
internal suspend fun ListenSession.playAlone(
    turn: PlaybackTurn,
    sound: SoundHold,
    create: () -> WordAudioPlayer,
    resolve: suspend (String, AyahKey) -> RecitationClip,
) = coroutineScope {
    // Before the sound is taken: one that lost it only for a while would come back when this one pauses.
    turn.pause()
    val before = turn.taken.value
    val other =
        launch(start = CoroutineStart.UNDISPATCHED) {
            turn.taken.first { it != before }
            paused = true
        }
    try {
        if (sound.take { paused = true }) play(create, resolve) else paused = true
    } finally {
        sound.release()
        other.cancel()
    }
}
