package com.haithamassoli.aywabayan.ui.study.panel

import com.haithamassoli.aywabayan.ui.listening.assetsKeepWhatWasRead
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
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
import platform.AVFoundation.AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.CMTimeRangeValue
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.forwardPlaybackEndTime
import platform.AVFoundation.loadedTimeRanges
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.playImmediatelyAtRate
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.CoreMedia.CMTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.CMTimeRangeGetEnd
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSTimer
import platform.Foundation.NSURL
import platform.Foundation.NSValue
import platform.darwin.NSObjectProtocol

internal actual fun createWordAudioPlayer(): WordAudioPlayer = AvWordAudioPlayer()

internal actual fun wordAudioPlayers(): WordAudioPlayers =
    object : WordAudioPlayers {
        private val file = if (assetsKeepWhatWasRead) ReadFile() else null

        override fun create(): WordAudioPlayer = AvWordAudioPlayer(file)

        // Going on would fetch the file again, and an asset without a player only takes memory.
        override fun pause() = Unit

        override fun release() {
            file?.asset = null
        }
    }

/**
 * The file heard last. An [asset] keeps what was read of it for the next item made of it. Opened anew for each
 * repetition of an ayah, a surah file was fetched each time from the ayah to its end: AVPlayer has no limit to what it
 * reads ahead on a fast connection, and does not take the file from a cache.
 */
private class ReadFile {
    private var reopened = 0
    var asset: AVURLAsset? = null
        set(value) {
            field = value.takeIf { reopened < MOST_REOPENED }
        }

    /**
     * A clip of [asset] was not heard, or so it seemed, and starts over from the file opened anew. Were the system wrong
     * about that, each ayah would be recited twice: so after [MOST_REOPENED] every clip opens the file for itself.
     */
    fun reopen() {
        reopened++
        asset = null
    }

    private companion object {
        const val MOST_REOPENED = 2
    }
}

/**
 * [WordAudioPlayer] over a fresh [AVPlayer] per clip. Without key-value observing, a timer on the main run loop
 * polls the player while it loads: it reports playing once the player's time control says so, and a failure once
 * the item's status turns to failed or loading takes too long. That is how a clip that never starts (offline, a
 * missing file, a stalled network) is noticed; a periodic time observer would not do, as it follows the item's
 * clock, which never moves then. The end of a clip, or a failure while it plays, arrives as an item notification.
 * A stretch of a longer file waits for the item to be ready, seeks to its start and ends at the item's end time.
 *
 * An asset that was refused the rest of its file once, as its connection was lost, may never ask for it again. The
 * player then waits for ever, or its clock runs over the ayah without a sound and says that it was heard to its end.
 * So of one taken from [file] only what has arrived counts as heard, and [AFRESH_POLLS] without it open the file anew,
 * as if it had not been here.
 */
@OptIn(ExperimentalForeignApi::class)
private class AvWordAudioPlayer(
    private val file: ReadFile? = null,
) : WordAudioPlayer {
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
        currentUrl = source
        this.start = start
        this.end = end
        mutableState.value = PlaybackState.LOADING
        open(source)
    }

    private fun open(source: String) {
        tearDown()
        val nsUrl = if (source.startsWith("/")) NSURL.fileURLWithPath(source) else NSURL.URLWithString(source)
        if (nsUrl == null) return finish(PlaybackState.FAILED)
        // The playback category keeps recitation audible with the ring/silent switch on silent.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)

        // A file on the device has nothing to fetch.
        val file = file?.takeIf { !source.startsWith("/") }
        val known = file?.asset?.takeIf { it.URL == nsUrl }
        val asset = known ?: file?.let { AVURLAsset(nsUrl, null) }
        if (known == null) file?.asset = asset
        val item = asset?.let { AVPlayerItem(asset = it) } ?: AVPlayerItem(uRL = nsUrl)
        end?.let { item.forwardPlaybackEndTime = CMTimeMake(it, MILLIS) }
        follow(AVPlayer(playerItem = item), item, isKnown = known != null) {
            if (known != null) {
                file?.reopen()
                open(source)
            } else {
                file?.asset = null
                finish(PlaybackState.FAILED)
            }
        }
    }

    /**
     * Starts [item] once it can, and says what becomes of it. [isKnown]: its file is the one heard before. What is here
     * of that is heard at once: on a connection hardly faster than the voice AVPlayer would first judge it for seconds.
     * But not before it is here: told to, the player's clock sets off without a sound, and the ayah loses its beginning.
     */
    private fun follow(
        player: AVPlayer,
        item: AVPlayerItem,
        isKnown: Boolean,
        fail: () -> Unit,
    ) {
        this.player = player

        val isHere = { !isKnown || item.hasArrived(player.currentTime().millis()) }

        watchEnd(item, isHere, fail)
        val patience = if (isKnown) AFRESH_POLLS else LOADING_TIMEOUT_POLLS
        var polls = 0f
        var seeking = start > 0
        var arriving = false
        val begin = { if (isKnown) arriving = true else player.play() }
        val timer =
            NSTimer.timerWithTimeInterval(POLL_SECONDS, repeats = true) { _ ->
                polls += player.silence()
                when {
                    // A seek with a completion is only accepted once the item is ready.
                    seeking && item.status == AVPlayerItemStatusReadyToPlay -> {
                        seeking = false
                        seek(player, begin)
                    }

                    arriving && item.hasArrived(start, slack = 0L) -> {
                        arriving = false
                        player.playImmediatelyAtRate(1f)
                    }

                    // A stalled network keeps the player waiting with no error; give up as MediaPlayer would.
                    item.status == AVPlayerItemStatusFailed || polls > patience -> {
                        fail()
                    }

                    player.timeControlStatus == AVPlayerTimeControlStatusPlaying -> {
                        if (!isKnown) {
                            // Only loading needs watching; the notifications above take it from here.
                            pollTimer?.invalidate()
                            pollTimer = null
                        }
                        if (isHere()) polls = 0f
                        mutableState.value = PlaybackState.PLAYING
                    }
                }
            }
        // The common modes keep the timer firing while UIKit tracks a touch, where the default mode pauses it.
        NSRunLoop.mainRunLoop.addTimer(timer, NSRunLoopCommonModes)
        pollTimer = timer
        if (!seeking) begin()
    }

    private fun seek(
        player: AVPlayer,
        then: () -> Unit,
    ) = player.seekToTime(CMTimeMake(start, MILLIS), CMTimeMake(0, 1), CMTimeMake(0, 1)) { done ->
        if (done && this.player === player) then()
    }

    private fun watchEnd(
        item: AVPlayerItem,
        isHere: () -> Boolean,
        fail: () -> Unit,
    ) {
        val center = NSNotificationCenter.defaultCenter
        notificationObservers +=
            center.addObserverForName(AVPlayerItemDidPlayToEndTimeNotification, item, NSOperationQueue.mainQueue) {
                if (isHere()) finish(PlaybackState.IDLE) else fail()
            }
        notificationObservers +=
            center.addObserverForName(AVPlayerItemFailedToPlayToEndTimeNotification, item, NSOperationQueue.mainQueue) {
                fail()
            }
    }

    /**
     * How much of the patience a poll in silence takes. Little when the player itself says that it waits for the
     * connection in the middle of a clip: once that is back it goes on, and nothing that was read is lost.
     */
    private fun AVPlayer.silence(): Float {
        val isHalted = timeControlStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
        return if (isHalted && mutableState.value == PlaybackState.PLAYING) HALTED_POLL else 1f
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

    /** Whether the sound at [position] is here. What the item says of it can be a moment old. */
    private fun AVPlayerItem.hasArrived(
        position: Long,
        slack: Long = ARRIVAL_MILLIS,
    ): Boolean =
        loadedTimeRanges.any {
            val range = (it as NSValue).CMTimeRangeValue
            val from = range.useContents { this.start.readValue() }.millis()
            position in from..CMTimeRangeGetEnd(range).millis() + slack
        }

    private companion object {
        const val POLL_SECONDS = 0.1

        /** 15 s of loading: far more than a one-second clip needs on a working connection. */
        const val LOADING_TIMEOUT_POLLS = 150

        /** A file may end this much before the time it says. */
        const val ARRIVAL_MILLIS = 250L

        /** 5 s: at 192 kbps an ayah further on, of which nothing was here yet, was heard after 3.7. */
        const val AFRESH_POLLS = 50

        /** So 10 s of a halt. */
        const val HALTED_POLL = 0.5f
    }
}

private const val MILLIS = 1000

/** 0 while it is not known, as the duration of a stream is at first. */
@OptIn(ExperimentalForeignApi::class)
private fun CValue<CMTime>?.millis(): Long =
    this?.let { CMTimeGetSeconds(it) }?.takeIf { it.isFinite() }?.let { (it * MILLIS).toLong() } ?: 0L
