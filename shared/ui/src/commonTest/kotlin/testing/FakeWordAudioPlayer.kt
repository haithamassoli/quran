package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.ui.study.panel.PlaybackState
import io.github.haithamassoli44.quran.ui.study.panel.WordAudioPlayer
import kotlinx.coroutines.flow.MutableStateFlow

/** Records what the view model asked for; tests drive [state] by hand. */
internal class FakeWordAudioPlayer : WordAudioPlayer {
    override val state = MutableStateFlow(PlaybackState.IDLE)
    val toggled = mutableListOf<String>()
    var released = false
        private set

    override fun toggle(url: String) {
        toggled += url
    }

    override fun release() {
        released = true
    }
}
