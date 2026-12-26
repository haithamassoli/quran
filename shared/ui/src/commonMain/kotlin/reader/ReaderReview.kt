package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.haithamassoli.aywabayan.ui.hifz.HifzStep
import com.haithamassoli.aywabayan.ui.settings.ReviewMoments
import com.haithamassoli.aywabayan.ui.settings.ReviewRestEffect
import org.koin.compose.koinInject

/**
 * Something plays, moves the page or listens, which the store's review prompt must not interrupt. Not while reading
 * aloud is introduced or failed either: both show a dialog.
 */
internal fun ReaderSessions.busy(
    voice: VoiceFollow,
    listening: ReaderListening,
): Boolean = voice.phase != VoiceFollow.Phase.IDLE || moving || listening.playing

/**
 * The rests of the reader where the store's review prompt may show: the open index, and the end of today's [portion],
 * which earns it too.
 */
@Composable
internal fun ReaderRestEffect(
    portion: HifzStep?,
    index: DrawerState,
    sessions: ReaderSessions,
) {
    val moments = koinInject<ReviewMoments>()
    val done = portion?.finished == true
    LaunchedEffect(done, moments) { if (done) moments.earn() }
    ReviewRestEffect(resting = done || (index.isOpen && !sessions.moving), moments)
}
