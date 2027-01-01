package com.haithamassoli.aywabayan.ui.listening

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Something of the app that goes on sounding without its screen: the recitation or «الإذاعة». */
internal interface LastingVoice {
    /** Asked to play: it is heard or loads. */
    val sounding: Boolean

    fun pause()

    /**
     * Another one begins: this one falls silent and leaves the system's media controls, the speaker and the connection
     * to it. Its place stays.
     */
    fun giveWay()
}

/**
 * Which of them may sound, as only one does at a time. Each takes the turn when it begins, and what sounds for a moment
 * or listens (the audio of a word, the reader's own voice) pauses whoever has it: nothing has to know all the others,
 * and «الإذاعة» is not set up for a reader who never opens it.
 */
internal class PlaybackTurn {
    private var voice: LastingVoice? = null
    private val times = MutableStateFlow(0)

    /** Counts the times one of them began. */
    val taken = times.asStateFlow()

    val sounding get() = voice?.sounding == true

    fun take(next: LastingVoice) {
        val before = voice
        voice = next
        if (before !== next) before?.giveWay()
        times.value++
    }

    fun pause() {
        voice?.pause()
    }

    /** Nothing that lasts is heard from now on, and the system offers nothing to play. */
    fun end() {
        voice?.giveWay()
    }
}
