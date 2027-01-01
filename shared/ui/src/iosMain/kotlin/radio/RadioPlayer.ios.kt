package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.haithamassoli.aywabayan.core.radio.RadioProgram
import com.haithamassoli.aywabayan.core.radio.RadioSection
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import com.haithamassoli.aywabayan.ui.listening.BackgroundTask
import com.haithamassoli.aywabayan.ui.listening.SystemControls
import com.haithamassoli.aywabayan.ui.listening.TransportControls
import com.haithamassoli.aywabayan.ui.listening.attempt
import com.haithamassoli.aywabayan.ui.listening.observeHeadphonesGone
import com.haithamassoli.aywabayan.ui.listening.observeInterruptions
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.AVFoundation.AVErrorDecoderNotFound
import platform.AVFoundation.AVErrorFileFormatNotRecognized
import platform.AVFoundation.AVFoundationErrorDomain
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemMetadataOutput
import platform.AVFoundation.AVPlayerItemMetadataOutputPushDelegateProtocol
import platform.AVFoundation.AVPlayerItemPlaybackStalledNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemTrack
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVTimedMetadataGroup
import platform.AVFoundation.addOutput
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.presentationSize
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.stringValue
import platform.AVFoundation.timeControlStatus
import platform.CoreGraphics.CGRectZero
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSTimer
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorFileDoesNotExist
import platform.Foundation.NSURLErrorNoPermissionsToReadFile
import platform.Foundation.NSURLErrorUserAuthenticationRequired
import platform.Foundation.NSUnderlyingErrorKey
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.distantFuture
import platform.MediaPlayer.MPMediaItemArtwork
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyArtwork
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyIsLiveStream
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.QuartzCore.CATransaction
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.NSObjectProtocol
import platform.darwin.dispatch_get_main_queue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal actual fun createRadioPlayer(
    remote: TransportControls,
    resolve: suspend (String) -> String,
): RadioPlayer = IosRadioPlayer(remote, resolve)

/**
 * An AVPlayer that may take its time, unlike the one of the recitation: it waits until enough has arrived to play on
 * without a break. An interruption and the headphones are as there.
 *
 * TooManyFunctions is suppressed for the reason given there: one player and the system's say in it share their state.
 */
@Suppress("TooManyFunctions")
@OptIn(ExperimentalForeignApi::class)
private class IosRadioPlayer(
    private val remote: TransportControls,
    private val resolve: suspend (String) -> String,
) : RadioPlayer {
    private val scope = MainScope()
    private val session = AVAudioSession.sharedInstance()
    private val player = AVPlayer()
    private var program: RadioProgram? = null
    private var events: RadioEvents? = null
    private var controls: SystemControls? = null
    private var line = ""
    private var opening: Job? = null
    private var watch: Watch? = null

    /** iOS suspends an app that is silent in the background, also one that waits for its connection. */
    private val reaching = BackgroundTask { events?.failed(RadioFailure.CONNECTION) }
    private var paused = false

    /** Heard when an interruption began: its end may start it again, unless the reader paused it meanwhile. */
    private var interrupted = false
    private val pauseByReader = {
        interrupted = false
        remote.pause()
    }
    private var cover: Pair<RadioSection, MPMediaItemArtwork>? = null
    private var drawing: Job? = null

    override val place
        get() =
            CMTimeGetSeconds(player.currentTime()).takeIf { player.currentItem != null && it.isFinite() }?.seconds
                ?: Duration.ZERO
    override val length
        get() =
            player.currentItem
                ?.duration
                ?.let { CMTimeGetSeconds(it) }
                ?.takeIf { it.isFinite() && program?.media?.live == false }
                ?.seconds

    init {
        // For as long as the app lives: an interruption that begins while a station is asked for stops it too.
        observeInterruptions(
            began = {
                val heard = controls != null && !paused
                remote.pause()
                interrupted = heard
            },
            over = { mayResume ->
                val resume = interrupted && mayResume
                interrupted = false
                if (resume) remote.play()
            },
        )
        observeHeadphonesGone(pauseByReader)
    }

    override fun play(
        program: RadioProgram,
        from: Duration,
        events: RadioEvents,
    ) {
        letGo()
        line = program.detail
        this.program = program
        this.events = events
        paused = false
        interrupted = false
        reaching.begin()
        controls?.close()
        controls = SystemControls(remote, pauseByReader, seekable = !program.media.live) { paused }
        showCover(program.section)
        publish()
        opening =
            scope.launch {
                // AVPlayer does not go where the Saudi station's host sends it, which names no HTTPS.
                val address = if (program.sentOn) attempt { resolve(program.url) } else program.url
                val url = address?.let { NSURL.URLWithString(it) }
                when {
                    url == null -> events.failed(RadioFailure.CONNECTION)
                    !activate() -> events.failed(RadioFailure.BUSY)
                    else -> open(AVPlayerItem(uRL = url), from, events)
                }
            }
    }

    private fun open(
        item: AVPlayerItem,
        from: Duration,
        events: RadioEvents,
    ) {
        if (from > Duration.ZERO) item.seekToTime(from.toTime(), completionHandler = null)
        watch = Watch(item, events)
        player.replaceCurrentItemWithPlayerItem(item)
        player.play()
    }

    private fun activate() =
        (
            session.category == AVAudioSessionCategoryPlayback ||
                session.setCategory(AVAudioSessionCategoryPlayback, error = null)
        ) && session.setActive(true, error = null)

    override fun hold() {
        player.pause()
        rest()
    }

    override fun release() {
        letGo()
        rest()
    }

    /** Paused under the system's controls, which offer to play it again. */
    private fun rest() {
        interrupted = false
        paused = true
        reaching.end()
        publish()
    }

    override fun resume() {
        interrupted = false
        if (!activate()) {
            events?.failed(RadioFailure.BUSY)
            return
        }
        paused = false
        player.play()
        watch?.wake()
        publish()
    }

    override fun stop() {
        if (controls == null) return
        letGo()
        rest()
        controls?.close()
        controls = null
        drawing?.cancel()
        program = null
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
        session.setActive(false, withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, error = null)
    }

    /** Ends the connection. */
    private fun letGo() {
        events = null
        opening?.cancel()
        watch?.close()
        watch = null
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
    }

    override fun seekTo(place: Duration) {
        player.seekToTime(place.toTime()) { publish() }
    }

    override fun describe(line: String) {
        this.line = line
        publish()
    }

    @Composable
    override fun Picture(modifier: Modifier) {
        UIKitView(factory = { PictureView(player) }, modifier = modifier, onRelease = { it.close() })
    }

    private fun showCover(section: RadioSection) {
        if (cover?.first == section) return
        cover = null
        drawing?.cancel()
        drawing =
            scope.launch {
                val image = attempt { radioCover(section).png }?.let { UIImage.imageWithData(it.toNSData()) }
                if (image != null) {
                    cover = section to MPMediaItemArtwork(image.size) { image }
                    publish()
                }
            }
    }

    private fun publish() {
        val program = program ?: return
        if (controls == null) return
        val rate = if (paused || watch?.sounds != true) 0.0 else 1.0
        val info =
            mutableMapOf<Any?, Any>(
                MPMediaItemPropertyTitle to program.name,
                MPMediaItemPropertyArtist to line,
                MPNowPlayingInfoPropertyIsLiveStream to program.media.live,
                MPNowPlayingInfoPropertyPlaybackRate to rate,
            )
        length?.let {
            info[MPMediaItemPropertyPlaybackDuration] = it.inWholeSeconds
            info[MPNowPlayingInfoPropertyElapsedPlaybackTime] = place.inWholeSeconds
        }
        cover?.let { info[MPMediaItemPropertyArtwork] = it.second }
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = info
    }

    /**
     * Follows one item, with a timer as there is no key-value observing here. It ticks as often as a change has to be
     * seen while the item loads or stalls, and hardly at all while it sounds: a station is listened to for hours with
     * the screen off, and the system tells by itself when it stalls or ends.
     */
    private inner class Watch(
        private val item: AVPlayerItem,
        private val events: RadioEvents,
    ) {
        var sounds = false
            private set
        private var silentTicks = 0
        private var hasPicture = false
        private val observers = mutableListOf<NSObjectProtocol>()

        // The output keeps no hold on it.
        private val titles = Titles { if (isOpen) events.title(it) }
        private val ticker = NSTimer.timerWithTimeInterval(TICK_SECONDS, repeats = true) { _ -> tick() }
        private val isOpen get() = watch === this

        init {
            observe(AVPlayerItemDidPlayToEndTimeNotification) {
                // The next part is asked for in the background.
                reaching.begin()
                events.ended()
            }
            observe(AVPlayerItemFailedToPlayToEndTimeNotification) { fail() }
            observe(AVPlayerItemPlaybackStalledNotification) { wake() }
            if (program?.media?.live == true) {
                val output = AVPlayerItemMetadataOutput(identifiers = null)
                output.setDelegate(titles, dispatch_get_main_queue())
                item.addOutput(output)
            }
            ticker.tolerance = TICK_SECONDS / 2
            NSRunLoop.mainRunLoop.addTimer(ticker, NSRunLoopCommonModes)
        }

        private fun observe(
            name: String?,
            action: () -> Unit,
        ) {
            val center = NSNotificationCenter.defaultCenter
            observers += center.addObserverForName(name, item, NSOperationQueue.mainQueue) { _ -> if (isOpen) action() }
        }

        fun wake() {
            ticker.fireDate = NSDate()
        }

        fun close() {
            ticker.invalidate()
            observers.forEach(NSNotificationCenter.defaultCenter::removeObserver)
            observers.clear()
        }

        private fun tick() {
            if (!isOpen) return
            if (!hasPicture) showShape()
            when {
                item.status == AVPlayerItemStatusFailed -> fail()

                player.timeControlStatus == AVPlayerTimeControlStatusPlaying -> sound()

                // Until [wake], on resuming.
                paused -> ticker.fireDate = NSDate.distantFuture

                else -> wait()
            }
        }

        private fun sound() {
            silentTicks = 0
            if (!sounds) {
                sounds = true
                reaching.end()
                publish()
                events.heard()
            }
            // The size of the picture may come a moment after the sound.
            val rests = hasPicture || program?.media?.picture == false
            if (isOpen && rests) ticker.fireDate = NSDate.dateWithTimeIntervalSinceNow(REST_SECONDS)
        }

        private fun wait() {
            if (sounds) {
                sounds = false
                reaching.begin()
                publish()
                events.waiting()
            }
            if (++silentTicks > PATIENT_TICKS && isOpen) fail(RadioFailure.CONNECTION)
        }

        private fun showShape() {
            val ratio = item.presentationSize.useContents { if (height > 0) width / height else 0.0 }
            if (ratio > 0) {
                hasPicture = true
                events.picture(ratio.toFloat())
            }
        }

        private fun fail() {
            reaching.begin()
            fail(if (item.error.isRefusal()) RadioFailure.UNAVAILABLE else RadioFailure.CONNECTION)
        }

        private fun fail(failure: RadioFailure) {
            events.failed(failure)
            // It would try on by itself, and be cut off by the next connection if it came back.
            if (isOpen) letGo()
        }
    }

    private companion object {
        const val TICK_SECONDS = 0.25
        const val REST_SECONDS = 5.0

        /** 15 s without a sound: the connection is taken to be lost, and the program is asked for again. */
        const val PATIENT_TICKS = 60
    }
}

/** What asking again does not change: the host refuses, or what it sends cannot be played. */
private fun NSError?.isRefusal(): Boolean {
    val error = this ?: return false
    val refused =
        when (error.domain) {
            NSURLErrorDomain -> error.code in REFUSALS
            AVFoundationErrorDomain -> error.code in UNPLAYABLE
            else -> false
        }
    return refused || (error.userInfo[NSUnderlyingErrorKey] as? NSError).isRefusal()
}

private val REFUSALS =
    setOf(NSURLErrorFileDoesNotExist, NSURLErrorNoPermissionsToReadFile, NSURLErrorUserAuthenticationRequired)
private val UNPLAYABLE = setOf(AVErrorFileFormatNotRecognized, AVErrorDecoderNotFound)

@OptIn(ExperimentalForeignApi::class)
private fun Duration.toTime() = CMTimeMake(inWholeMilliseconds, MILLIS)

private const val MILLIS = 1000

/** What a station sends between its sound: the name of what it broadcasts. */
private class Titles(
    private val onTitle: (String) -> Unit,
) : NSObject(),
    AVPlayerItemMetadataOutputPushDelegateProtocol {
    override fun metadataOutput(
        output: AVPlayerItemMetadataOutput,
        didOutputTimedMetadataGroups: List<*>,
        fromPlayerItemTrack: AVPlayerItemTrack?,
    ) {
        didOutputTimedMetadataGroups
            .filterIsInstance<AVTimedMetadataGroup>()
            .flatMap { it.items }
            .filterIsInstance<AVMetadataItem>()
            .firstNotNullOfOrNull { it.stringValue }
            ?.let(onTitle)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class PictureView(
    player: AVPlayer,
) : UIView(frame = CGRectZero.readValue()) {
    private val picture = AVPlayerLayer.playerLayerWithPlayer(player)

    init {
        backgroundColor = UIColor.blackColor
        userInteractionEnabled = false
        picture.videoGravity = AVLayerVideoGravityResizeAspect
        layer.addSublayer(picture)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        // A layer of its own would glide to its new size after the view.
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        picture.setFrame(bounds)
        CATransaction.commit()
    }

    fun close() {
        picture.player = null
    }
}
