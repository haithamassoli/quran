package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable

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
