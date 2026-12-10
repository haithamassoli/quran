package io.github.haithamassoli44.quran.ui.study.panel

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.timeControlStatus
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTimer
import platform.Foundation.NSURL
import platform.darwin.NSObjectProtocol

internal actual fun createWordAudioPlayer(): WordAudioPlayer = AvWordAudioPlayer()

/**
 * [WordAudioPlayer] over a fresh [AVPlayer] per clip. Without key-value observing, a timer on the main run loop
 * polls the player while it loads: it reports playing once the player's time control says so, and a failure once
 * the item's status turns to failed. That is how a clip that never starts (offline, a missing file) is noticed; a
 * periodic time observer would not do, as it follows the item's clock, which never moves then. The end of a clip,
 * or a failure while it plays, arrives as an item notification.
 */
@OptIn(ExperimentalForeignApi::class)
private class AvWordAudioPlayer : WordAudioPlayer {
    private val mutableState = MutableStateFlow(PlaybackState.IDLE)
    override val state: StateFlow<PlaybackState> = mutableState.asStateFlow()

    private var player: AVPlayer? = null
    private var pollTimer: NSTimer? = null
    private val notificationObservers = mutableListOf<NSObjectProtocol>()
    private var currentUrl: String? = null

    override fun toggle(url: String) {
        val busy = mutableState.value == PlaybackState.LOADING || mutableState.value == PlaybackState.PLAYING
        if (busy && url == currentUrl) {
            tearDown()
            mutableState.value = PlaybackState.IDLE
        } else {
            play(url)
        }
    }

    override fun release() {
        tearDown()
        mutableState.value = PlaybackState.IDLE
    }

    private fun play(url: String) {
        tearDown()
        currentUrl = url
        val nsUrl = NSURL.URLWithString(url)
        if (nsUrl == null) {
            mutableState.value = PlaybackState.FAILED
            return
        }
        // The playback category keeps recitation audible with the ring/silent switch on silent.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)

        val item = AVPlayerItem(uRL = nsUrl)
        val player = AVPlayer(playerItem = item)
        this.player = player
        mutableState.value = PlaybackState.LOADING

        val center = NSNotificationCenter.defaultCenter
        notificationObservers +=
            center.addObserverForName(AVPlayerItemDidPlayToEndTimeNotification, item, NSOperationQueue.mainQueue) {
                tearDown()
                mutableState.value = PlaybackState.IDLE
            }
        notificationObservers +=
            center.addObserverForName(AVPlayerItemFailedToPlayToEndTimeNotification, item, NSOperationQueue.mainQueue) {
                tearDown()
                mutableState.value = PlaybackState.FAILED
            }
        pollTimer =
            NSTimer.scheduledTimerWithTimeInterval(POLL_SECONDS, repeats = true) { _ ->
                when {
                    item.status == AVPlayerItemStatusFailed -> {
                        tearDown()
                        mutableState.value = PlaybackState.FAILED
                    }

                    player.timeControlStatus == AVPlayerTimeControlStatusPlaying -> {
                        // Only loading needs watching; the notifications above take it from here.
                        pollTimer?.invalidate()
                        pollTimer = null
                        mutableState.value = PlaybackState.PLAYING
                    }
                }
            }
        player.play()
    }

    private fun tearDown() {
        val center = NSNotificationCenter.defaultCenter
        notificationObservers.forEach { center.removeObserver(it) }
        notificationObservers.clear()
        pollTimer?.invalidate()
        pollTimer = null
        player?.pause()
        player = null
    }

    private companion object {
        const val POLL_SECONDS = 0.1
    }
}
