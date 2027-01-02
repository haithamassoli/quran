package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.ui.text.font.createFontFamilyResolver
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeEnded
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.AVFoundation.AVAudioTimePitchAlgorithmSpectral
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.AVURLAssetPreferPreciseDurationAndTimingKey
import platform.AVFoundation.CMTimeRangeValue
import platform.AVFoundation.audioTimePitchAlgorithm
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.loadedTimeRanges
import platform.AVFoundation.pause
import platform.AVFoundation.playImmediatelyAtRate
import platform.AVFoundation.rate
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.CMTimeRangeGetEnd
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSTimer
import platform.Foundation.NSURL
import platform.Foundation.NSValue
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.distantFuture
import platform.MediaPlayer.MPChangePlaybackPositionCommandEvent
import platform.MediaPlayer.MPMediaItemArtwork
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyArtwork
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommand
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandEvent
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.UIKit.UIImage
import platform.darwin.NSObjectProtocol
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal actual fun createPlatformPlayer(remote: RemoteControls): PlatformPlayer =
    createPlatformPlayer(remote, SystemConnection())

/** Tests tell with [connection] that it is gone, which a simulator cannot be made to say. */
internal fun createPlatformPlayer(
    remote: RemoteControls,
    connection: Connection,
): PlatformPlayer = IosPlayer(remote, connection)

/**
 * One audio session across ayahs; only the item changes at each boundary. AVPlayer plays a file on the device, a
 * surah streamed from the network and an ayah that is still arriving ([ArrivingAsset]) alike. Each item is a
 * [Stretch], which follows it with a timer.
 *
 * An interruption (a call, Siri, an alarm, another app's video) pauses the recitation as a music player does, and
 * when it ends with the system's word that playback may resume, the recitation goes on by itself, unless the reader
 * pressed play or pause meanwhile.
 *
 * TooManyFunctions is suppressed: as on Android, one player's lifecycle and the system's say in it share their state.
 */
@Suppress("TooManyFunctions")
@OptIn(ExperimentalForeignApi::class)
private class IosPlayer(
    private val remote: RemoteControls,
    private val connection: Connection,
) : PlatformPlayer {
    private val session = AVAudioSession.sharedInstance()
    private var stretch: Stretch? = null
    private var controls: SystemControls? = null

    /** The surah after the one being heard, once the end is near. */
    private var next: NextFile? = null

    /**
     * The last file asked of a host came fast: the silence is short anyway, and AVPlayer takes a megabyte of the next one
     * before it can be stopped.
     */
    private var isLinkFast = false

    /**
     * Tried on iOS 27 only, and Apple does not say that an asset keeps what was read of it: where it does not, the data
     * of opening it early is spent for nothing. Before [OPENING_SINCE_IOS] is lowered, count on that version what is
     * asked of the host as one surah follows another.
     */
    private val opensAhead =
        NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion >= OPENING_SINCE_IOS }

    // iOS may suspend us between two ayahs while fetching a cache miss with the screen locked.
    private val loading = BackgroundTask { remote.giveUpLoading() }
    private var title = ""
    private var artist = ""

    /** Only a stretch that has started is paused: the controller stops one that still loads. */
    private var paused = false
    private val artwork = NowPlayingArtwork { publish() }

    /** Reciting when an interruption began: its end may resume the recitation. Any command of the reader clears it. */
    private var interrupted = false

    /**
     * A pause asked for while the interruption had already paused the recitation reaches no [pause]: the controller
     * sees nothing to pause. It must still keep the interruption's end from starting the voice again.
     */
    private val pauseByReader = {
        interrupted = false
        remote.pause()
    }

    init {
        // For the player's lifetime, not the recitation's: an interruption that began while the next ayah loaded
        // stops the recitation, and its end must still start it again, unless the headphones went meanwhile.
        observeInterruptions(::onInterrupted, ::onInterruptionOver)
        // The recitation must not move to the speaker.
        observeHeadphonesGone(pauseByReader)
    }

    /**
     * Tried on iOS 27 only, and Apple does not say how AVPlayer treats a file whose rest is late. An older iOS waits for
     * the whole file. Before [ARRIVING_SINCE_IOS] is lowered, try on that version: a long ayah on a slow connection, a cut
     * that ends and one that does not, both also behind another app, and going on to the next ayah.
     */
    override val playsArriving =
        NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion >= ARRIVING_SINCE_IOS }

    override var speed = 1f
        set(value) {
            field = value
            val current = stretch ?: return
            if (current.stage == Stage.PLAYING && !paused) current.audio.rate = value
            // A faster pace reaches the end sooner than the tick already planned.
            current.wake()
            publish()
        }

    override fun prepare(
        title: String,
        artist: String,
        surah: Int,
    ) {
        releaseClip()
        // Another choice needs the connection for itself. The surah that was to come loses nothing: what is here stays.
        next?.close()
        this.title = title
        this.artist = artist
        artwork.show(surah)
        paused = false
        interrupted = false
        if (controls == null) controls = SystemControls(remote, pauseByReader) { paused }
        loading.begin()
        publish()
    }

    override fun play(
        clip: RecitationClip,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: (PlaybackFailure?) -> Unit,
    ) {
        // Keeps the background task prepare() began: it ends once the new stretch is heard.
        stretch?.close()
        stretch = null
        // Without a connection the reader is told at once, not after what is here was heard.
        val opened = next?.takeIf { it.isOpen && it.clip.source == clip.source && !connection.isGone }
        closeNext()
        val arriving = clip.arriving?.let(::ArrivingAsset)
        val asset = arriving?.asset ?: opened?.asset ?: assetAt(clip.source) ?: return onError(null)
        val item = AVPlayerItem(asset = asset)
        item.audioTimePitchAlgorithm = AVAudioTimePitchAlgorithmSpectral
        stretch = Stretch(AVPlayer(playerItem = item), item, clip, arriving, Callbacks(onStarted, onEnded, onError))
        stretch?.isPartial = opened != null
    }

    private fun closeNext() {
        next?.close()
        next = null
    }

    /** Opens what [remote] says is heard in [left], and lets go of what it was before the reader chose otherwise. */
    private fun openNext(left: Duration) {
        if (!opensAhead || left > OPENING_AHEAD) return closeNext()
        connection.watch()
        // In Low Data Mode nothing is spent: the reader may stop before the next surah.
        val clip = if (connection.mayBeSpent && !isLinkFast) remote.comingUp(left) else null
        if (clip == next?.clip) return
        closeNext()
        if (clip != null) next = assetAt(clip.source)?.let { NextFile(clip, it) }
    }

    private fun assetAt(source: String): AVURLAsset? {
        val local = source.startsWith("/")
        val url = (if (local) NSURL.fileURLWithPath(source) else NSURL.URLWithString(source)) ?: return null
        // Exact timing makes AVFoundation read a whole MP3 first: cheap on the device, a long wait over the network.
        // Without it a stream seeks by its bitrate, which is exact here: the catalogs take only files of constant bitrate.
        return AVURLAsset.URLAssetWithURL(url, mapOf<Any?, Any?>(AVURLAssetPreferPreciseDurationAndTimingKey to local))
    }

    override fun continueTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean {
        val current = stretch
        if (current == null || !clip.follows(current.clip)) return false
        current.clip = clip.copy(start = current.clip.end!!)
        current.callbacks = current.callbacks.copy(onEnded = onEnded)
        current.continued = true
        this.title = title
        publish()
        return true
    }

    override fun goBackTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean {
        val current = stretch
        if (current == null || clip.source != current.clip.source || !current.canGoTo(clip)) return false
        closeNext()
        paused = false
        interrupted = false
        loading.begin()
        current.goBackTo(clip, onEnded)
        this.title = title
        publish()
        return true
    }

    override fun pause() {
        interrupted = false
        closeNext()
        stretch?.audio?.pause()
        paused = true
        loading.end()
        publish()
    }

    override fun resume() {
        interrupted = false
        val current = stretch ?: return
        if (!startPlayback(current.audio)) fail(PlaybackFailure.BUSY)
    }

    override fun waitAt(
        clip: RecitationClip,
        title: String,
    ) {
        interrupted = false
        this.title = title
        publish(elapsed = clip.start.toDouble() / MILLIS)
    }

    override fun stop() {
        interrupted = false
        closeNext()
        connection.close()
        if (controls == null) return
        releaseClip()
        controls?.close()
        controls = null
        artwork.stop()
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
        session.setActive(false, withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, error = null)
    }

    private fun onInterrupted() {
        val reciting = controls != null && !paused
        remote.pause()
        interrupted = reciting
    }

    private fun onInterruptionOver(mayResume: Boolean) {
        val resume = interrupted && mayResume
        interrupted = false
        if (resume) remote.play()
    }

    private fun startPlayback(audio: AVPlayer): Boolean {
        val ready =
            (
                session.category == AVAudioSessionCategoryPlayback ||
                    session.setCategory(AVAudioSessionCategoryPlayback, error = null)
            ) &&
                session.setActive(true, error = null)
        if (ready) {
            audio.playImmediatelyAtRate(speed)
            paused = false
            stretch?.wake()
            publish()
        }
        return ready
    }

    private fun fail(failure: PlaybackFailure? = null) {
        val error = stretch?.callbacks?.onError
        releaseClip()
        error?.invoke(failure)
    }

    private fun releaseClip() {
        loading.end()
        stretch?.close()
        stretch = null
    }

    private fun publish(elapsed: Double? = null) {
        val current = stretch
        val audio = current?.audio
        val duration =
            audio
                ?.currentItem
                ?.duration
                ?.let { CMTimeGetSeconds(it) }
                ?.takeIf { it.isFinite() } ?: 0.0
        val place = elapsed ?: audio?.currentTime()?.let { CMTimeGetSeconds(it) }?.takeIf { it.isFinite() } ?: 0.0
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo =
            mapOf<Any?, Any>(
                MPMediaItemPropertyTitle to title,
                MPMediaItemPropertyArtist to artist,
                MPMediaItemPropertyPlaybackDuration to duration,
                MPNowPlayingInfoPropertyElapsedPlaybackTime to place,
                MPNowPlayingInfoPropertyPlaybackRate to
                    if (paused || current?.stage != Stage.PLAYING) 0.0 else speed.toDouble(),
            ) + listOfNotNull(artwork.current?.let { MPMediaItemPropertyArtwork to it })
    }

    /**
     * One item and the stretch of it to hear. A timer on the main run loop follows it, as there is no key-value
     * observing here: it starts the stretch once the item can seek, reports it started once the voice is heard, and
     * reports its end once the position reaches it, since AVPlayer has no stop point that can move while it plays.
     *
     * The timer ticks every [TICK_SECONDS] while the stretch loads, starts or stalls, and as its end nears. In
     * between it sleeps ([rest]): ticking throughout woke the main thread 33 times a second for as long as a
     * recitation was open, paused under the reader or playing with the screen locked.
     */
    private inner class Stretch(
        val audio: AVPlayer,
        private val item: AVPlayerItem,
        var clip: RecitationClip,
        private val arriving: ArrivingAsset?,
        var callbacks: Callbacks,
    ) {
        var stage = Stage.LOADING
            private set
        var continued = false

        /** The voice reached the end of a stretch, and what comes next is being decided. */
        private var ending = false

        /** Only what [NextFile] or an earlier stretch read of it is here so far, and no more of it came since. */
        var isPartial = false

        /** What had been fetched as the voice began, see [restArrives]. */
        private var fetchedBefore = 0L

        /** All of the file is here, or on a host that AVPlayer asks itself. */
        private val isWhole get() = clip.arriving?.whole != false

        /** What [isWhole] was at the last tick. */
        private var wasWhole = isWhole

        /** The item is no longer at its beginning. */
        private var moved = false
        private var ticks = 0
        private val observers = mutableListOf<NSObjectProtocol>()
        private val ticker = NSTimer.timerWithTimeInterval(TICK_SECONDS, repeats = true) { _ -> tick() }

        init {
            val center = NSNotificationCenter.defaultCenter
            observers +=
                center.addObserverForName(AVPlayerItemDidPlayToEndTimeNotification, item, NSOperationQueue.mainQueue) {
                    // One that was on its way as the voice went back belongs to the time before.
                    if (stretch === this@Stretch && stage != Stage.LOADING && stage != Stage.SEEKING) {
                        // Told of an error, AVPlayer said the same of a sound that broke off. [ArrivingAsset] tells it of
                        // none, and should it still say so, the rest of the ayah is not passed over.
                        if (isWhole) reachArrivedEnd() else fail()
                    }
                }
            observers +=
                center.addObserverForName(
                    AVPlayerItemFailedToPlayToEndTimeNotification,
                    item,
                    NSOperationQueue.mainQueue,
                ) {
                    // It may come before a tick sees the failure.
                    if (stretch === this@Stretch && !startsOver(hasFailed = true)) fail()
                }
            // The common modes keep the timer firing while UIKit tracks a touch, where the default mode pauses it.
            NSRunLoop.mainRunLoop.addTimer(ticker, NSRunLoopCommonModes)
        }

        /**
         * Ticks now, ending a rest: the voice resumed, or its pace changed and the rest planned for the old pace is
         * too long.
         */
        fun wake() {
            ticker.fireDate = NSDate()
        }

        fun close() {
            ticker.invalidate()
            val center = NSNotificationCenter.defaultCenter
            observers.forEach { center.removeObserver(it) }
            observers.clear()
            audio.pause()
            arriving?.close()
        }

        private fun tick() {
            if (stretch !== this || startsOver()) return
            if (item.status == AVPlayerItemStatusFailed) return fail()
            // The rest of the ayah came during a stall: the player has a moment to go on with it.
            if (isWhole && !wasWhole) ticks = 0
            wasWhole = isWhole
            when (stage) {
                Stage.LOADING -> {
                    load()
                }

                Stage.SEEKING -> {
                    ticks++
                    if (waitsInVain()) fail()
                }

                Stage.STARTING -> {
                    starting()
                }

                Stage.PLAYING -> {
                    follow()
                }
            }
        }

        /**
         * When the rest of a file was refused once, AVPlayer plays what is here and never asks again, also with the
         * connection long back. Asked for anew, it is heard or fails as one that nothing was here of.
         */
        private fun startsOver(hasFailed: Boolean = item.status == AVPlayerItemStatusFailed): Boolean {
            val patience =
                when {
                    connection.isGone -> 0
                    stage == Stage.PLAYING -> HALTED_TICKS
                    else -> AFRESH_TICKS
                }
            val halted = isPartial && (hasFailed || ticks > patience)
            if (halted) startOver()
            return halted
        }

        private fun startOver() {
            isPartial = false
            remote.startOver()
        }

        /**
         * An ayah the reader goes to has to be here with its beginning. One that is not is asked for anew, which tells at
         * once when the connection is gone: sought in this item it may never come. What is repeated was heard from this
         * item, which fetches it again should it have let go of it.
         */
        fun canGoTo(clip: RecitationClip): Boolean {
            val start = clip.start.toDouble()
            return ending || isHere(start, minOf(start + BEGINNING_MILLIS, fileEnd()))
        }

        /** Another stretch of the same item, from its start: it is sought and started as the first one was. */
        fun goBackTo(
            clip: RecitationClip,
            onEnded: () -> Unit,
        ) {
            audio.pause()
            this.clip = clip
            callbacks = callbacks.copy(onEnded = onEnded)
            stage = Stage.LOADING
            moved = true
            isPartial = !ending && !isHere(clip.start.toDouble(), fileEnd())
            ticks = 0
            wake()
        }

        /** Seeks to the stretch once the item can. */
        private fun load() {
            ticks++
            if (waitsInVain()) return fail()
            if (item.status != AVPlayerItemStatusReadyToPlay) return
            stage = Stage.SEEKING
            if (clip.start <= 0 && !moved) {
                begin()
            } else {
                val target = clip
                audio.seekToTime(CMTimeMake(target.start, MILLIS), CMTimeMake(0, 1), CMTimeMake(0, 1)) { done ->
                    // Another stretch chosen on the way ends this seek undone.
                    if (stretch === this@Stretch && clip === target) {
                        if (done) begin() else fail()
                    }
                }
            }
        }

        private fun begin() {
            stage = Stage.STARTING
            if (!startPlayback(audio)) fail(PlaybackFailure.BUSY)
        }

        private fun starting() {
            if (audio.timeControlStatus == AVPlayerTimeControlStatusPlaying) {
                stage = Stage.PLAYING
                // The speed setter leaves a starting player alone: it was started at the speed of that moment, and
                // the reader may have moved the slider since.
                if (audio.rate != speed) audio.rate = speed
                ticks = 0
                fetchedBefore = item.fetchedBytes()
                loading.end()
                publish()
                callbacks.onStarted()
            } else {
                ticks++
                if (waitsInVain()) fail()
            }
        }

        /**
         * Nothing was heard for too long, or for a moment when no more of the ayah will come. As long as it arrives, who
         * fetches it knows better whether to wait: on a connection slower than the voice a stall can last minutes.
         */
        private fun waitsInVain(): Boolean =
            when {
                clip.arriving
                    ?.arrival
                    ?.value
                    ?.failed == true -> ticks > END_STALL_TICKS

                isWhole -> ticks > LOADING_TIMEOUT_TICKS

                else -> false
            }

        private fun follow() {
            // A stream that stopped arriving waits to play for ever, with no notification: give up as the
            // loading stages do. A paused player has a rate of zero and is not waiting.
            val waiting = audio.rate != 0f && audio.timeControlStatus != AVPlayerTimeControlStatusPlaying
            ticks = if (waiting) ticks + 1 else 0
            val position = CMTimeGetSeconds(audio.currentTime()) * MILLIS
            val end = clip.end?.toDouble() ?: Double.POSITIVE_INFINITY
            val fileEnd = fileEnd()
            lookAhead(position, fileEnd)
            when {
                // AVPlayer now and then halts a stream it has whole a tenth of a second before its end, to wait for
                // more of it: nothing is left to arrive, and the end is never notified. A connection that is only slow
                // has a moment to bring the rest, and an ayah that is still arriving is not over.
                ticks > END_STALL_TICKS && isWhole && position >= fileEnd - END_STALL_MILLIS -> reachArrivedEnd()

                waitsInVain() -> fail()

                // Paused (by an interruption, say) right at the end: going on to the next ayah now would play it.
                // [wake] on resume brings this tick back.
                position >= end -> if (paused) rest(null) else reachArrivedEnd()

                !waiting -> rest((minOf(end, fileEnd) - position) / MILLIS)
            }
        }

        /** The next file may be opened once this one has all it needs of the connection. */
        private fun lookAhead(
            position: Double,
            fileEnd: Double,
        ) {
            val isAllHere = isHere(position, fileEnd)
            if (isAllHere || restArrives()) isPartial = false
            // Right at the end of the file the rate can be zero already while the status still says playing. Nothing left
            // at that rate is no duration, which would end the app, and the next file opened just before has to stay.
            val rate = audio.rate
            if (isAllHere && rate > 0f && audio.timeControlStatus == AVPlayerTimeControlStatusPlaying) {
                if (!clip.source.startsWith("/")) isLinkFast = item.cameFast()
                openNext(((fileEnd - position) / rate).milliseconds)
            }
        }

        /** From then on the file is one like any other: when it stalls, more of it is on its way. */
        private fun restArrives() = isPartial && item.fetchedBytes() > fetchedBefore + ARRIVED_BYTES

        /** All from [position] to [fileEnd] arrived: the next file would take the bandwidth of what is still to come. */
        private fun isHere(
            position: Double,
            fileEnd: Double,
        ): Boolean =
            if (clip.source.startsWith("/")) {
                isWhole && fileEnd.isFinite()
            } else {
                item.loadedTimeRanges.any {
                    val range = (it as NSValue).CMTimeRangeValue
                    val from = CMTimeGetSeconds(range.useContents { this.start.readValue() }) * MILLIS
                    val to = CMTimeGetSeconds(CMTimeRangeGetEnd(range)) * MILLIS
                    from <= position && to >= fileEnd - END_STALL_MILLIS
                }
            }

        /** Where the file ends, in milliseconds, or never as long as it is not known. */
        private fun fileEnd() =
            CMTimeGetSeconds(item.duration).takeIf { it.isFinite() }?.let { it * MILLIS } ?: Double.POSITIVE_INFINITY

        /**
         * Sleeps until the next tick worth taking. Paused by the reader: until [wake]. Otherwise most of the way to
         * the end, [left] seconds of audio away, or [REST_SECONDS] while the end is not known or the system holds the
         * voice: then only a stall needs noticing, and one that starts during a rest is counted from the tick that
         * sees it.
         */
        private fun rest(left: Double?) {
            val rate = audio.rate
            val seconds =
                when {
                    paused && rate == 0f -> null
                    left == null || rate == 0f -> REST_SECONDS
                    else -> (left / rate - TICK_SECONDS).coerceAtMost(REST_SECONDS)
                }
            if (seconds == null) {
                ticker.fireDate = NSDate.distantFuture
            } else if (seconds > TICK_SECONDS) {
                ticker.fireDate = NSDate.dateWithTimeIntervalSinceNow(seconds)
            }
        }

        /**
         * The clock of a file whose connection was cut can run to the end of an ayah of which nothing came. In one that
         * the voice went to, such an ayah was not heard: the file is opened anew for it.
         */
        private fun reachArrivedEnd() {
            val position = CMTimeGetSeconds(audio.currentTime()) * MILLIS
            if (moved && !isHere(position, position)) startOver() else reachEnd()
        }

        /** Pauses at the end of the stretch unless the callback carried the voice on into the next one. */
        private fun reachEnd() {
            continued = false
            ending = true
            callbacks.onEnded()
            ending = false
            if (stretch === this && !continued) audio.pause()
        }
    }

    private enum class Stage { LOADING, SEEKING, STARTING, PLAYING }

    private data class Callbacks(
        val onStarted: () -> Unit,
        val onEnded: () -> Unit,
        val onError: (PlaybackFailure?) -> Unit,
    )

    private companion object {
        const val ARRIVING_SINCE_IOS = 27
        const val OPENING_SINCE_IOS = 27

        /** On the slowest connections tried, the timings of the next surah and its beginning took this long. */
        val OPENING_AHEAD = 15.seconds
        const val TICK_SECONDS = 0.03

        /** The longest rest, which bounds how late a pace or position the plan missed is seen. */
        const val REST_SECONDS = 1.0
        const val MILLIS = 1000

        /** How near the end of its file a voice that waits for more of it is taken to be over. */
        const val END_STALL_MILLIS = 250

        /** Of an ayah, enough to begin with while more of it comes. */
        const val BEGINNING_MILLIS = 1_000

        /** Half a second. */
        const val END_STALL_TICKS = 16

        /** 6 s, more than the first answers take on the slowest connections tried. */
        const val AFRESH_TICKS = 200

        /**
         * 2 s, once all that was here was heard. On the slowest connection tried the rest came up to a second late; asked
         * for anew it would take six.
         */
        const val HALTED_TICKS = 66

        /** More than a request that is refused counts for. */
        const val ARRIVED_BYTES = 4_000L

        /** 30 s: a surah streamed on a slow connection, then the seek into it, or a stream that stalls. */
        const val LOADING_TIMEOUT_TICKS = 1000
    }
}

/**
 * Calls [action] on the main thread whenever the voice loses what it was heard through (headphones unplugged, a
 * speaker out of reach), until the returned observer is removed.
 */
internal fun observeHeadphonesGone(action: () -> Unit): NSObjectProtocol =
    NSNotificationCenter.defaultCenter.addObserverForName(
        AVAudioSessionRouteChangeNotification,
        AVAudioSession.sharedInstance(),
        NSOperationQueue.mainQueue,
    ) {
        val reason = (it?.userInfo?.get(AVAudioSessionRouteChangeReasonKey) as? NSNumber)?.unsignedLongLongValue
        if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) action()
    }

/**
 * Tells on the main thread when a call, Siri, an alarm or another app's video takes the speaker, and when it gives it
 * back, with the system's word whether the voice may go on. Until the returned observer is removed.
 */
internal fun observeInterruptions(
    began: () -> Unit,
    over: (mayResume: Boolean) -> Unit,
): NSObjectProtocol =
    NSNotificationCenter.defaultCenter.addObserverForName(
        AVAudioSessionInterruptionNotification,
        AVAudioSession.sharedInstance(),
        NSOperationQueue.mainQueue,
    ) {
        val info = it?.userInfo
        when ((info?.get(AVAudioSessionInterruptionTypeKey) as? NSNumber)?.unsignedLongLongValue) {
            AVAudioSessionInterruptionTypeBegan -> {
                began()
            }

            AVAudioSessionInterruptionTypeEnded -> {
                val options = (info[AVAudioSessionInterruptionOptionKey] as? NSNumber)?.unsignedLongLongValue ?: 0uL
                over(options and AVAudioSessionInterruptionOptionShouldResume != 0uL)
            }
        }
    }

/**
 * The lock screen's commands. [pause] also cancels the resume an interruption's end would bring.
 *
 * @param seekable the place may be chosen there too ([TransportControls.seekTo]).
 */
internal class SystemControls(
    remote: TransportControls,
    pause: () -> Unit,
    seekable: Boolean = false,
    paused: () -> Boolean,
) {
    private val targets = mutableMapOf<MPRemoteCommand, Any>()

    init {
        with(MPRemoteCommandCenter.sharedCommandCenter()) {
            playCommand.bind(remote::play)
            pauseCommand.bind(pause)
            togglePlayPauseCommand.bind { if (paused()) remote.play() else pause() }
            previousTrackCommand.bind(remote::previous)
            nextTrackCommand.bind(remote::next)
            if (seekable) {
                changePlaybackPositionCommand.bindEvent { event ->
                    (event as? MPChangePlaybackPositionCommandEvent)?.let { remote.seekTo(it.positionTime.seconds) }
                }
            }
        }
    }

    fun close() {
        // What is heard next may have no place to choose.
        MPRemoteCommandCenter.sharedCommandCenter().changePlaybackPositionCommand.enabled = false
        targets.forEach { (command, token) -> command.removeTarget(token) }
        targets.clear()
    }

    private fun MPRemoteCommand.bind(action: () -> Unit) = bindEvent { action() }

    private fun MPRemoteCommand.bindEvent(action: (MPRemoteCommandEvent?) -> Unit) {
        enabled = true
        targets[this] =
            addTargetWithHandler { event ->
                NSOperationQueue.mainQueue.addOperationWithBlock {
                    if (this in targets) action(event)
                }
                MPRemoteCommandHandlerStatusSuccess
            }
    }
}

/**
 * The surah's cover on the lock screen and in Control Centre, drawn once per surah off the main thread; [drawn] is
 * told when it is ready, to publish it with the rest of the now-playing information.
 */
@OptIn(ExperimentalForeignApi::class)
private class NowPlayingArtwork(
    private val drawn: () -> Unit,
) {
    private val scope = MainScope()
    private val artworks by lazy { KoinPlatform.getKoin().get<SurahArtworks>() }
    private val fonts by lazy { createFontFamilyResolver() }
    private var surah = 0
    private var drawing: Job? = null
    var current: MPMediaItemArtwork? = null
        private set

    fun show(surah: Int) {
        if (this.surah == surah) return
        this.surah = surah
        current = null
        drawing?.cancel()
        drawing =
            scope.launch {
                val png =
                    attempt {
                        // Drawn on main, where SurahArtworks keeps its cache; the 720 px PNG is encoded off it.
                        val image = artworks.image(surah, fonts)
                        withContext(Dispatchers.Default) { image.encodeToPng() }
                    }
                val image = png?.let { UIImage.imageWithData(it.toNSData()) }
                if (this@NowPlayingArtwork.surah != surah) return@launch
                if (image == null) {
                    // The next prepare of this surah tries again.
                    this@NowPlayingArtwork.surah = 0
                    return@launch
                }
                current = MPMediaItemArtwork(image.size) { image }
                drawn()
            }
    }

    /**
     * Playback stopped and the now-playing information is gone: a cover still being drawn must not bring it back.
     * The images stay cached in [SurahArtworks], so the next start draws again at little cost.
     */
    fun stop() {
        drawing?.cancel()
        drawing = null
        surah = 0
        current = null
    }
}
