package com.haithamassoli.aywabayan.ui.radio

import android.content.Context
import android.media.session.PlaybackState
import android.os.PowerManager
import android.view.Surface
import androidx.annotation.OptIn
import androidx.compose.foundation.AndroidExternalSurface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.metadata.MetadataDecoderFactory
import androidx.media3.exoplayer.metadata.MetadataRenderer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.ts.AdtsExtractor
import com.haithamassoli.aywabayan.core.radio.RadioMedia
import com.haithamassoli.aywabayan.core.radio.RadioProgram
import com.haithamassoli.aywabayan.core.radio.RadioSection
import com.haithamassoli.aywabayan.ui.listening.AndroidSession
import com.haithamassoli.aywabayan.ui.listening.TransportControls
import com.haithamassoli.aywabayan.ui.listening.attempt
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** ExoPlayer follows the redirects itself, also where a host names an address without HTTPS: nothing to [resolve]. */
@Suppress("UnusedParameter")
internal actual fun createRadioPlayer(
    remote: TransportControls,
    resolve: suspend (String) -> String,
): RadioPlayer = ExoRadioPlayer(GlobalContext.get().get<Context>().applicationContext, remote)

/**
 * Media3's ExoPlayer, which the recitation does without: MediaPlayer reads no titles out of a station, tells nothing of
 * a connection that broke off and gives up the stream with it.
 *
 * It keeps the speaker, the network and the processor to itself while something sounds ([ExoPlayer.setWakeMode]), pauses
 * for the headphones that are pulled out and waits for a call to end. Only what it plays is built in: naming the
 * extractors and the renderers keeps the others out of the app.
 *
 * Most of Media3 is marked as unstable API (`UnstableApi`) though it ships in stable releases, as in
 * [com.haithamassoli.aywabayan.ui.listening.RecitationMedia].
 */
@OptIn(UnstableApi::class)
// One player's lifecycle and the system's say in it share their state, as in the player of the recitation.
@Suppress("TooManyFunctions")
private class ExoRadioPlayer(
    private val context: Context,
    private val remote: TransportControls,
) : RadioPlayer,
    Player.Listener {
    private val scope = MainScope()
    private val http =
        DefaultHttpDataSource
            .Factory()
            // The Saudi station's host sends on to an address without HTTPS, which Android refuses; it has one with it.
            .setCrossProtocolRedirectsForceOriginal(true)

    /**
     * Asks once more for what broke off, before [RadioController] does with its own patience, and not for what was
     * refused: the listener is told so at once.
     */
    private val patience =
        object : DefaultLoadErrorHandlingPolicy(1) {
            override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo) =
                if (info.exception.refused) C.TIME_UNSET else super.getRetryDelayMsFor(info)
        }

    private val files =
        ProgressiveMediaSource
            .Factory(
                http,
                ExtractorsFactory {
                    arrayOf(
                        Mp3Extractor(Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING),
                        AdtsExtractor(),
                        Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED),
                    )
                },
            ).setLoadErrorHandlingPolicy(patience)
    private val channels = HlsMediaSource.Factory(http).setLoadErrorHandlingPolicy(patience)

    /**
     * ExoPlayer holds the processor awake while it loads and plays, and lets go of it when a program fails. This one
     * bridges the wait before it is asked for again, with a limit in case it never is.
     */
    private val reaching =
        context
            .getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AyWaBayan:radio")
            .apply { setReferenceCounted(false) }
    private var exo: ExoPlayer? = null
    private var session: AndroidSession? = null
    private var events: RadioEvents? = null
    private var surface: Surface? = null
    private var cover: RadioCover? = null
    private var drawing: Job? = null

    /** Asked to sound, and not heard since. */
    private var asked = false

    override val place get() = (exo?.currentPosition ?: 0L).milliseconds
    override val length
        get() = exo?.duration?.takeIf { it != C.TIME_UNSET && exo?.isCurrentMediaItemLive == false }?.milliseconds

    override fun play(
        program: RadioProgram,
        from: Duration,
        events: RadioEvents,
    ) {
        this.events = events
        reaching.acquire(REACHING_MILLIS)
        val session = session ?: AndroidSession(context, remote).also { session = it }
        val live = program.media.live
        session.prepare(program.name, program.detail, "radio/${program.id}", live, seekable = !live)
        showCover(program.section)
        // Android 15+ grants the speaker in the background only once the service is in the foreground.
        session.whenForeground { ready ->
            if (this.events !== events) return@whenForeground
            if (ready) open(program, from) else events.failed(RadioFailure.BUSY)
        }
    }

    private fun open(
        program: RadioProgram,
        from: Duration,
    ) {
        val exo = exo ?: create().also { exo = it }
        val item = MediaItem.fromUri(program.url)
        val sources = if (program.media == RadioMedia.CHANNEL) channels else files
        val source = sources.createMediaSource(item)
        exo.setMediaSource(source, if (from > Duration.ZERO) from.inWholeMilliseconds else C.TIME_UNSET)
        exo.prepare()
        asked = true
        exo.play()
    }

    private fun create(): ExoPlayer {
        val renderers =
            RenderersFactory { handler, video, audio, _, metadata ->
                arrayOf<Renderer>(
                    MediaCodecAudioRenderer(context, MediaCodecSelector.DEFAULT, handler, audio),
                    MediaCodecVideoRenderer
                        .Builder(context)
                        .setAllowedJoiningTimeMs(JOINING_MILLIS)
                        .setEventHandler(handler)
                        .setEventListener(video)
                        .setMaxDroppedFramesToNotify(DROPPED_FRAMES)
                        .build(),
                    MetadataRenderer(metadata, handler.looper, MetadataDecoderFactory.DEFAULT),
                )
            }
        val attributes =
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                // Words matter: it waits for another sound rather than going on quietly under it.
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build()
        // What arrives in one go lasts for a while, in which the phone's radio may sleep.
        val load =
            DefaultLoadControl
                .Builder()
                .setBufferDurationsMs(MIN_BUFFER_MILLIS, MAX_BUFFER_MILLIS, START_MILLIS, RESUME_MILLIS)
                .build()
        return ExoPlayer
            .Builder(context, renderers, files)
            .setLoadControl(load)
            .setAudioAttributes(attributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .also {
                it.addListener(this)
                it.setVideoSurface(surface)
            }
    }

    override fun hold() {
        exo?.pause()
        publish(PlaybackState.STATE_PAUSED)
    }

    override fun resume() {
        session?.whenForeground { ready ->
            asked = true
            if (ready) exo?.play() else events?.failed(RadioFailure.BUSY)
            // Paused on its way to another place, it says nothing new of that.
            if (ready && exo?.playbackState == Player.STATE_BUFFERING) events?.waiting()
        }
    }

    override fun release() {
        events = null
        letGo()
        publish(PlaybackState.STATE_PAUSED)
    }

    override fun stop() {
        events = null
        letGo()
        exo?.release()
        exo = null
        drawing?.cancel()
        session?.close()
        session = null
    }

    /** Ends the connection and frees the decoders. */
    private fun letGo() {
        exo?.stop()
        exo?.clearMediaItems()
        if (reaching.isHeld) reaching.release()
    }

    override fun seekTo(place: Duration) {
        exo?.seekTo(place.inWholeMilliseconds)
        // While it sounds, [onIsPlayingChanged] tells the controls once it does again.
        if (exo?.playWhenReady == false) publish(PlaybackState.STATE_PAUSED)
    }

    override fun describe(line: String) {
        session?.describe(line)
    }

    @Composable
    override fun Picture(modifier: Modifier) {
        AndroidExternalSurface(modifier) {
            onSurface { surface, _, _ ->
                this@ExoRadioPlayer.surface = surface
                exo?.setVideoSurface(surface)
                surface.onDestroyed {
                    if (this@ExoRadioPlayer.surface === this) this@ExoRadioPlayer.surface = null
                    exo?.clearVideoSurface(this)
                }
            }
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (!isPlaying) return
        asked = false
        if (reaching.isHeld) reaching.release()
        publish(PlaybackState.STATE_PLAYING)
        events?.heard()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_BUFFERING -> {
                // One that is paused loads the place it was sought to, and stays paused.
                if (exo?.playWhenReady == true) {
                    publish(PlaybackState.STATE_BUFFERING)
                    events?.waiting()
                }
            }

            Player.STATE_ENDED -> {
                reaching.acquire(REACHING_MILLIS)
                events?.ended()
            }

            // Loaded during a call, it waits for that and not for the network. Else it is heard once it plays.
            Player.STATE_READY -> {
                if (waitsForSpeaker) events?.heard()
            }

            // A failure comes with its error.
            Player.STATE_IDLE -> {
                Unit
            }
        }
    }

    /** Another sound has the speaker for a while, and it goes on after that. What is paused is told of it too. */
    private val waitsForSpeaker
        get() =
            exo?.let { it.playWhenReady && it.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE } ==
                true

    /** The controls go on reporting playback, which keeps the service. */
    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
        if (waitsForSpeaker) publish(PlaybackState.STATE_PLAYING, speed = 0f)
    }

    /** The system stopped it: the headphones are gone, or another app took the speaker for good. */
    override fun onPlayWhenReadyChanged(
        playWhenReady: Boolean,
        reason: Int,
    ) {
        if (playWhenReady) return
        when (reason) {
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> {
                remote.pause()
            }

            // Also how a request for the speaker is refused during a call.
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> {
                if (asked) events?.failed(RadioFailure.BUSY) else remote.pause()
            }

            // Asked for here, or reported by [onPlaybackStateChanged].
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
            Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE,
            Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
            Player.PLAY_WHEN_READY_CHANGE_REASON_SUPPRESSED_TOO_LONG,
            -> {
                Unit
            }
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        reaching.acquire(REACHING_MILLIS)
        // Behind the live edge of a channel, it is asked for again from there.
        val away =
            error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW ||
                error.errorCode in PlaybackException.ERROR_CODE_IO_UNSPECIFIED until PARSING_ERRORS
        events?.failed(if (away && !error.cause.refused) RadioFailure.CONNECTION else RadioFailure.UNAVAILABLE)
    }

    override fun onMetadata(metadata: Metadata) {
        for (index in 0 until metadata.length()) {
            (metadata[index] as? IcyInfo)?.title?.let { events?.title(it) }
        }
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width == 0 || videoSize.height == 0) return
        events?.picture(videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height)
    }

    private fun publish(
        state: Int,
        speed: Float = if (state == PlaybackState.STATE_PLAYING) 1f else 0f,
    ) {
        session?.publish(state, place.inWholeMilliseconds, length?.inWholeMilliseconds, speed)
    }

    private fun showCover(section: RadioSection) {
        val ready = cover?.takeIf { it.section == section }
        session?.showArtwork(ready?.image?.asAndroidBitmap(), ready?.png)
        drawing?.cancel()
        if (ready != null) return
        drawing =
            scope.launch {
                val drawn = attempt { radioCover(section) } ?: return@launch
                cover = drawn
                session?.showArtwork(drawn.image.asAndroidBitmap(), drawn.png)
            }
    }

    private val Throwable?.refused get() = (this as? InvalidResponseCodeException)?.responseCode in REFUSALS

    private companion object {
        /** More than the longest wait between two tries and the time one takes to fail. */
        const val REACHING_MILLIS = 60_000L
        const val MIN_BUFFER_MILLIS = 20_000
        const val MAX_BUFFER_MILLIS = 60_000
        const val START_MILLIS = 1_000
        const val RESUME_MILLIS = 3_000
        const val JOINING_MILLIS = 5_000L
        const val DROPPED_FRAMES = 50

        /** What asking again does not change. */
        val REFUSALS = setOf(401, 403, 404, 410)

        /** The error codes of the network and its files go up to this one. */
        const val PARSING_ERRORS = PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
    }
}
