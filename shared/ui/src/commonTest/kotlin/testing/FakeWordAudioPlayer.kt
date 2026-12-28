package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.ui.study.panel.PlaybackState
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import kotlinx.coroutines.flow.MutableStateFlow

/** Records what the view model asked for; tests drive [state] by hand. */
internal class FakeWordAudioPlayer : WordAudioPlayer {
    override val state = MutableStateFlow(PlaybackState.IDLE)
    override var progress = 0f
    val toggled = mutableListOf<String>()

    /** Where each stretch played from [play] starts and ends. */
    val stretches = mutableListOf<Pair<Long, Long?>>()
    var released = false
        private set

    override fun toggle(url: String) {
        toggled += url
    }

    override fun play(
        source: String,
        start: Long,
        end: Long?,
    ) {
        toggled += source
        stretches += start to end
    }

    override fun release() {
        released = true
    }
}
