package com.haithamassoli.aywabayan.ui.listening

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.Foundation.NSError
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommand
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid
import platform.darwin.NSObject
import platform.darwin.NSObjectProtocol

internal actual fun createPlatformPlayer(remote: RemoteControls): PlatformPlayer = IosPlayer(remote)

/** One audio session across ayahs. Only the local file and its delegate change at each boundary. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosPlayer(
    private val remote: RemoteControls,
) : PlatformPlayer {
    private val session = AVAudioSession.sharedInstance()
    private var player: AVAudioPlayer? = null
    private var delegate: ClipDelegate? = null
    private var controls: SystemControls? = null
    private var loading = UIBackgroundTaskInvalid
    private var title = ""
    private var artist = ""
    private var paused = false

    override var speed = 1f
        set(value) {
            field = value
            player?.let {
                it.rate = value
                publish()
            }
        }

    override fun prepare(
        title: String,
        artist: String,
    ) {
        releaseClip()
        this.title = title
        this.artist = artist
        paused = false
        if (controls == null) controls = SystemControls(remote) { paused }
        // iOS may suspend us between two ayahs while fetching a cache miss with the screen locked.
        loading =
            UIApplication.sharedApplication.beginBackgroundTaskWithExpirationHandler {
                endLoading()
                remote.pause()
            }
        publish()
    }

    override fun play(
        path: String,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: () -> Unit,
    ) {
        // initWithContentsOfURL:error: can return nil if the file was removed or is corrupt.
        val clip =
            memScoped {
                val error = alloc<ObjCObjectVar<NSError?>>()
                error.value = null
                val audio = AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = error.ptr)
                if (error.value != null) return onError()
                audio
            }
        // Only before the first play() does the player accept to change its rate at all.
        clip.enableRate = true
        clip.rate = speed
        player = clip
        delegate = ClipDelegate(onEnded, onError)
        clip.delegate = delegate
        if (startClip()) onStarted() else onError()
    }

    override fun pause() {
        player?.pause()
        paused = true
        endLoading()
        publish()
    }

    override fun resume() {
        if (!startClip()) delegate?.onError?.invoke()
    }

    override fun stop() {
        if (controls == null) return
        releaseClip()
        controls?.close()
        controls = null
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
        session.setActive(false, withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, error = null)
    }

    private fun startClip(): Boolean {
        val started =
            (
                session.category == AVAudioSessionCategoryPlayback ||
                    session.setCategory(AVAudioSessionCategoryPlayback, error = null)
            ) &&
                session.setActive(true, error = null) &&
                player?.play() == true
        endLoading()
        if (started) {
            paused = false
            publish()
        }
        return started
    }

    private fun endLoading() {
        if (loading != UIBackgroundTaskInvalid) {
            UIApplication.sharedApplication.endBackgroundTask(loading)
            loading = UIBackgroundTaskInvalid
        }
    }

    private fun releaseClip() {
        endLoading()
        player?.delegate = null
        player?.stop()
        player = null
        delegate = null
    }

    private fun publish() {
        val clip = player
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo =
            mapOf<Any?, Any>(
                MPMediaItemPropertyTitle to title,
                MPMediaItemPropertyArtist to artist,
                MPMediaItemPropertyPlaybackDuration to (clip?.duration ?: 0.0),
                MPNowPlayingInfoPropertyElapsedPlaybackTime to (clip?.currentTime ?: 0.0),
                MPNowPlayingInfoPropertyPlaybackRate to if (paused || clip == null) 0.0 else speed.toDouble(),
            )
    }
}

private class ClipDelegate(
    private val onEnded: () -> Unit,
    val onError: () -> Unit,
) : NSObject(),
    AVAudioPlayerDelegateProtocol {
    override fun audioPlayerDidFinishPlaying(
        player: AVAudioPlayer,
        successfully: Boolean,
    ) {
        if (player.delegate === this) {
            if (successfully) onEnded() else onError()
        }
    }

    override fun audioPlayerDecodeErrorDidOccur(
        player: AVAudioPlayer,
        error: NSError?,
    ) {
        if (player.delegate === this) onError()
    }
}

/** Preserve the user's pause choice after a call or unplugged headphones. */
private class SystemControls(
    remote: RemoteControls,
    paused: () -> Boolean,
) {
    private val center = NSNotificationCenter.defaultCenter
    private val targets = mutableMapOf<MPRemoteCommand, Any>()
    private val observers = mutableListOf<NSObjectProtocol>()

    init {
        with(MPRemoteCommandCenter.sharedCommandCenter()) {
            playCommand.bind(remote::play)
            pauseCommand.bind(remote::pause)
            togglePlayPauseCommand.bind { if (paused()) remote.play() else remote.pause() }
            previousTrackCommand.bind(remote::previousSurah)
            nextTrackCommand.bind(remote::nextSurah)
        }
        observe(AVAudioSessionInterruptionNotification, AVAudioSessionInterruptionTypeKey) {
            if (it == AVAudioSessionInterruptionTypeBegan) remote.pause()
        }
        observe(AVAudioSessionRouteChangeNotification, AVAudioSessionRouteChangeReasonKey) {
            if (it == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) remote.pause()
        }
    }

    fun close() {
        targets.forEach { (command, token) -> command.removeTarget(token) }
        targets.clear()
        observers.forEach { center.removeObserver(it) }
        observers.clear()
    }

    private fun MPRemoteCommand.bind(action: () -> Unit) {
        enabled = true
        targets[this] =
            addTargetWithHandler {
                NSOperationQueue.mainQueue.addOperationWithBlock {
                    if (this in targets) action()
                }
                MPRemoteCommandHandlerStatusSuccess
            }
    }

    private fun observe(
        name: String?,
        key: String?,
        onEvent: (ULong) -> Unit,
    ) {
        observers +=
            center.addObserverForName(name, AVAudioSession.sharedInstance(), NSOperationQueue.mainQueue) {
                (it?.userInfo?.get(key) as? NSNumber)?.unsignedLongLongValue?.let(onEvent)
            }
    }
}
