package com.haithamassoli.aywabayan.ui.listening

/** System commands and the in-app buttons share one playback cursor. All callbacks run on main. */
internal interface RemoteControls {
    fun play()

    fun pause()

    fun nextSurah()

    fun previousSurah()
}

internal interface PlatformPlayer {
    fun prepare(
        title: String,
        artist: String,
    )

    fun play(
        path: String,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: () -> Unit,
    )

    fun pause()

    fun resume()

    fun stop()
}

internal expect fun createPlatformPlayer(remote: RemoteControls): PlatformPlayer
