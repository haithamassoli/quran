package com.haithamassoli.aywabayan.ui.study.panel

import kotlinx.cinterop.CValue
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
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.forwardPlaybackEndTime
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.CoreMedia.CMTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSTimer
import platform.Foundation.NSURL
import platform.darwin.NSObjectProtocol

internal actual fun createWordAudioPlayer(): WordAudioPlayer = AvWordAudioPlayer()

/**
 * [WordAudioPlayer] over a fresh [AVPlayer] per clip. Without key-value observing, a timer on the main run loop
 * polls the player while it loads: it reports playing once the player's time control says so, and a failure once
 * the item's status turns to failed or loading takes too long. That is how a clip that never starts (offline, a
 * missing file, a stalled network) is noticed; a periodic time observer would not do, as it follows the item's
 * clock, which never moves then. The end of a clip, or a failure while it plays, arrives as an item notification.
 * A stretch of a longer file waits for the item to be ready, seeks to its start and ends at the item's end time.
 */
@OptIn(ExperimentalForeignApi::class)
private class AvWordAudioPlayer : WordAudioPlayer {
    private val mutableState = MutableStateFlow(PlaybackState.IDLE)
    override val state: StateFlow<PlaybackState> = mutableState.asStateFlow()

    private var player: AVPlayer? = null
    private var pollTimer: NSTimer? = null
    private val notificationObservers = mutableListOf<NSObjectProtocol>()
    private var currentUrl: String? = null
    private var start = 0L
    private var end: Long? = null

    override val progress: Float
        get() {
            val player = player?.takeIf { mutableState.value == PlaybackState.PLAYING } ?: return 0f
            val length = end ?: player.currentItem?.duration.millis()
            return heardShare(player.currentTime().millis(), start, length)
        }

    override fun toggle(url: String) {
        if (mutableState.value.active && url == currentUrl) release() else play(url, 0, null)
    }

    override fun release() = finish(PlaybackState.IDLE)

    override fun play(
        source: String,
        start: Long,
        end: Long?,
    ) {
        tearDown()
        currentUrl = source
        this.start = start
        this.end = end
        val nsUrl = if (source.startsWith("/")) NSURL.fileURLWithPath(source) else NSURL.URLWithString(source)
        if (nsUrl == null) {
            mutableState.value = PlaybackState.FAILED
            return
        }
        // The playback category keeps recitation audible with the ring/silent switch on silent.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)

        val item = AVPlayerItem(uRL = nsUrl)
        if (end != null) item.forwardPlaybackEndTime = CMTimeMake(end, MILLIS)
        val player = AVPlayer(playerItem = item)
        this.player = player
        mutableState.value = PlaybackState.LOADING

        val center = NSNotificationCenter.defaultCenter
        notificationObservers +=
            center.addObserverForName(AVPlayerItemDidPlayToEndTimeNotification, item, NSOperationQueue.mainQueue) {
                finish(PlaybackState.IDLE)
            }
        notificationObservers +=
            center.addObserverForName(AVPlayerItemFailedToPlayToEndTimeNotification, item, NSOperationQueue.mainQueue) {
                finish(PlaybackState.FAILED)
            }
        var polls = 0
        var seeking = start > 0
        val timer =
            NSTimer.timerWithTimeInterval(POLL_SECONDS, repeats = true) { _ ->
                polls++
                when {
                    // A seek with a completion is only accepted once the item is ready.
                    seeking && item.status == AVPlayerItemStatusReadyToPlay -> {
                        seeking = false
                        player.seekToTime(CMTimeMake(start, MILLIS), CMTimeMake(0, 1), CMTimeMake(0, 1)) { done ->
                            if (done && this.player === player) player.play()
                        }
                    }

                    // A stalled network keeps the player waiting with no error; give up as MediaPlayer would.
                    item.status == AVPlayerItemStatusFailed || polls > LOADING_TIMEOUT_POLLS -> {
                        finish(PlaybackState.FAILED)
                    }

                    player.timeControlStatus == AVPlayerTimeControlStatusPlaying -> {
                        // Only loading needs watching; the notifications above take it from here.
                        pollTimer?.invalidate()
                        pollTimer = null
                        mutableState.value = PlaybackState.PLAYING
                    }
                }
            }
        // The common modes keep the timer firing while UIKit tracks a touch, where the default mode pauses it.
        NSRunLoop.mainRunLoop.addTimer(timer, NSRunLoopCommonModes)
        pollTimer = timer
        if (!seeking) player.play()
    }

    private fun finish(state: PlaybackState) {
        tearDown()
        mutableState.value = state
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

    /** 0 while it is not known, as the duration of a stream is at first. */
    private fun CValue<CMTime>?.millis(): Long =
        this?.let { CMTimeGetSeconds(it) }?.takeIf { it.isFinite() }?.let { (it * MILLIS).toLong() } ?: 0L

    private companion object {
        const val POLL_SECONDS = 0.1
        const val MILLIS = 1000

        /** 15 s of loading: far more than a one-second clip needs on a working connection. */
        const val LOADING_TIMEOUT_POLLS = 150
    }
}
