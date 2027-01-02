package com.haithamassoli.aywabayan.ui.listening

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.font.createFontFamilyResolver
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext
import java.io.IOException

internal actual fun createPlatformPlayer(remote: RemoteControls): PlatformPlayer =
    AndroidPlayer(GlobalContext.get().get<Context>().applicationContext, remote)

/**
 * The application owns the player. Recreating the activity must not cut a verse or replace the system session.
 * An ayah of a surah file is a stretch of it: the player seeks to its start and watches the position for its end,
 * since MediaPlayer has no stop point of its own.
 *
 * Audio focus works as in a music player. A sound that takes the speaker for a while (a notification, a call, a
 * voice message) holds the voice and gives it back when it ends, without the reader seeing a pause: the recitation
 * stays playing, as Media3 does, and the service stays in the foreground so the voice may go on from the background.
 * Words matter here, so the voice waits rather than ducking under the sound. An app that takes the speaker for good
 * (a video, a music player) pauses the recitation as the pause button would.
 *
 * TooManyFunctions is suppressed: one MediaPlayer's lifecycle, its audio focus and the watch for a stretch's end share
 * the same state, and split apart each piece would reach back into the others.
 */
@Suppress("TooManyFunctions")
private class AndroidPlayer(
    private val context: Context,
    private val remote: RemoteControls,
) : PlatformPlayer {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = speechAttributes()
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(::onFocusChange, Handler(Looper.getMainLooper()))
            .build()
    private val headphones = HeadphonesWatch(context) { remote.pause() }

    // MediaPlayer holds its own lock only during playback. Bridge the network and decoder gap between ayahs,
    // with a timeout in case a cancelled or stalled request never reaches play().
    private val buffering =
        context
            .getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AyWaBayan:buffering")
            .apply { setReferenceCounted(false) }

    private val streaming = StreamingLock(context)
    private val scope = MainScope()
    private val artworks by lazy { GlobalContext.get().get<SurahArtworks>() }
    private val artworkFonts by lazy { createFontFamilyResolver(context) }

    /**
     * The last cover drawn, with the surah it shows, so a cover is never given another surah's title. Its PNG is what
     * Media3 hands the system and a car.
     */
    private var artwork: Triple<Int, Bitmap, ByteArray>? = null
    private var artworkSurah = 0
    private var drawing: Job? = null
    private val main = Handler(Looper.getMainLooper())
    private var session: AndroidSession? = null
    private var clip: MediaPlayer? = null
    private var failure: ((PlaybackFailure?) -> Unit)? = null

    /** The stretch being heard, and what to call at its end. */
    private var stretch: RecitationClip? = null
    private var ended: (() -> Unit)? = null
    private var continued = false

    /** On the way to the start of this stretch: an end reported until then belongs to the time before. */
    private var sought: RecitationClip? = null

    /** Another sound has the speaker for a while: until AUDIOFOCUS_GAIN, nothing starts. */
    private var interrupted = false

    /** What to do when it gives the speaker back: go on with the voice it held, or start the stretch that loaded. */
    private var onRegained: (() -> Unit)? = null
    private val watch =
        object : Runnable {
            override fun run() {
                val player = clip
                val end = stretch?.end
                // The pace the player reports, not [speed]: an audio output that cannot stretch the sound keeps
                // its own, and a look planned for a slower one would come after the end.
                val (position, pace) =
                    try {
                        player?.let { it.currentPosition to it.playbackParams.speed }
                    } catch (_: IllegalStateException) {
                        null
                    } ?: return
                if (player == null || end == null) return
                if (position >= end) reachEnd(player) else main.postDelayed(this, nextLook(end - position, pace))
            }

            /**
             * When to look at the position again, [left] milliseconds of audio before the end at [pace]: most of
             * the way there in one sleep, then every [WATCH_MILLIS] as the end nears. Looking every [WATCH_MILLIS]
             * throughout woke the main thread 25 times a second for as long as a surah played, screen off included.
             */
            private fun nextLook(
                left: Long,
                pace: Float,
            ): Long = ((left / pace).toLong() - WATCH_MILLIS).coerceIn(WATCH_MILLIS, LOOK_MILLIS)
        }

    override var speed = 1f
        set(value) {
            field = value
            // A paused MediaPlayer takes a new speed for an order to play: start() applies it then. A held one may
            // still report playing for a moment after pause(), and a new speed would start it under the call.
            if (interrupted) return
            val player = clip?.takeIf { it.isPlaying } ?: return
            applySpeed(player)
            session?.publish(PlaybackState.STATE_PLAYING, player, speed)
            // A faster pace reaches the end sooner than the look already planned.
            watchEnd()
        }

    override fun prepare(
        title: String,
        artist: String,
        surah: Int,
    ) {
        buffering.acquire(BUFFER_TIMEOUT_MILLIS)
        release()
        if (session == null) {
            headphones.start()
            session = AndroidSession(context, remote)
        }
        session?.prepare(title, artist, CarChoice.Surah(surah).id)
        showArtwork(surah)
    }

    /** Drawn off the main thread once per surah; a new session after a stop is given the same image. */
    private fun showArtwork(surah: Int) {
        val ready = artwork?.takeIf { it.first == surah }
        session?.showArtwork(ready?.second, ready?.third)
        if (ready != null || (artworkSurah == surah && drawing?.isActive == true)) return
        artworkSurah = surah
        drawing?.cancel()
        drawing =
            scope.launch {
                val image = attempt { artworks.image(surah, artworkFonts) } ?: return@launch
                if (artworkSurah != surah) return@launch
                val bitmap = image.asAndroidBitmap()
                val png = attempt { withContext(Dispatchers.Default) { image.encodeToPng() } } ?: return@launch
                if (artworkSurah != surah) return@launch
                artwork = Triple(surah, bitmap, png)
                session?.showArtwork(bitmap, png)
            }
    }

    override fun play(
        clip: RecitationClip,
        onStarted: () -> Unit,
        onEnded: () -> Unit,
        onError: (PlaybackFailure?) -> Unit,
    ) {
        failure = onError
        stretch = clip
        ended = onEnded
        val player = MediaPlayer()
        this.clip = player
        sought = null
        streaming.hold(clip.source)
        player.setAudioAttributes(attributes)
        player.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        player.setOnErrorListener { source, _, _ ->
            if (source === this.clip) onError(null)
            true
        }
        player.setOnCompletionListener {
            if (it === this.clip && sought == null) reachEnd(it)
        }
        player.setOnSeekCompleteListener {
            if (it !== this.clip) return@setOnSeekCompleteListener
            val target = stretch
            if (sought != null && target != null && sought !== target) {
                // Another stretch was chosen on the way.
                sought = target
                it.seekTo(target.start, MediaPlayer.SEEK_CLOSEST)
            } else {
                sought = null
                if (!it.isPlaying) start(it, onStarted)
            }
        }
        player.setOnPreparedListener {
            if (it !== this.clip) return@setOnPreparedListener
            // SEEK_CLOSEST lands on the ayah itself rather than on the sync frame before it.
            if (clip.start > 0) it.seekTo(clip.start, MediaPlayer.SEEK_CLOSEST) else start(it, onStarted)
        }
        try {
            player.setDataSource(clip.source)
            player.prepareAsync()
        } catch (_: IOException) {
            onError(null)
        } catch (_: IllegalArgumentException) {
            onError(null)
        } catch (_: IllegalStateException) {
            onError(null)
        }
    }

    override fun continueTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean {
        val player = this.clip
        val previous = stretch
        if (player == null || previous == null || !clip.follows(previous)) return false
        stretch = clip.copy(start = previous.end!!)
        ended = onEnded
        continued = true
        session?.retitle(title, player, speed)
        return true
    }

    override fun goBackTo(
        clip: RecitationClip,
        title: String,
        onEnded: () -> Unit,
    ): Boolean {
        val player = this.clip?.takeIf { clip.source == stretch?.source } ?: return false
        buffering.acquire(BUFFER_TIMEOUT_MILLIS)
        val goes =
            try {
                if (player.isPlaying) player.pause()
                // Its listener, set in play(), starts the voice there, or goes on to [clip] from where it is going now.
                if (sought == null) player.seekTo(clip.start, MediaPlayer.SEEK_CLOSEST)
                true
            } catch (_: IllegalStateException) {
                false
            }
        if (goes) {
            if (sought == null) sought = clip
            // A voice that another sound holds is not the one to go on with.
            onRegained = null
            main.removeCallbacks(watch)
            stretch = clip
            ended = onEnded
            // The bar of the system stands still until the voice is heard there.
            session?.retitle(title, player, speed = 0f)
        }
        return goes
    }

    override fun pause() {
        forgetInterruption()
        main.removeCallbacks(watch)
        val player = clip
        if (player?.isPlaying == true) player.pause()
        if (buffering.isHeld) buffering.release()
        streaming.release()
        audio.abandonAudioFocusRequest(focus)
        session?.publish(PlaybackState.STATE_PAUSED, player)
    }

    override fun resume() {
        clip?.let { start(it) {} }
    }

    override fun waitAt(
        clip: RecitationClip,
        title: String,
    ) {
        session?.waitAt(title, clip.start)
    }

    override fun stop() {
        forgetInterruption()
        if (buffering.isHeld) buffering.release()
        release()
        audio.abandonAudioFocusRequest(focus)
        if (session != null) headphones.stop()
        session?.close()
        session = null
    }

    private fun start(
        player: MediaPlayer,
        onStarted: () -> Unit,
    ) {
        // Android 15+ grants focus in the background only once startForeground has actually run.
        session?.whenForeground { ready ->
            if (player !== clip) return@whenForeground
            if (interrupted) {
                // A call would have the focus request refused: the stretch starts when the speaker comes back.
                onRegained = { start(player, onStarted) }
                if (buffering.isHeld) buffering.release()
                streaming.release()
                session?.publish(PlaybackState.STATE_PLAYING, player)
                return@whenForeground
            }
            var refusal = PlaybackFailure.PLAYBACK
            val started =
                try {
                    val granted = ready && audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                    if (ready && !granted) refusal = PlaybackFailure.BUSY
                    if (granted) {
                        stretch?.let { streaming.hold(it.source) }
                        player.start()
                        applySpeed(player)
                    }
                    granted
                } catch (_: IllegalStateException) {
                    false
                }
            if (buffering.isHeld) buffering.release()
            if (started) {
                session?.publish(PlaybackState.STATE_PLAYING, player, speed)
                watchEnd()
                onStarted()
            } else {
                failure?.invoke(refusal)
            }
        }
    }

    private fun onFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> regain()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> hold()
            AudioManager.AUDIOFOCUS_LOSS -> remote.pause()
        }
    }

    /**
     * Holds the voice for a sound that has the speaker for a while. The focus request stays registered, which is
     * what brings AUDIOFOCUS_GAIN back, and the session goes on reporting playback, frozen, which keeps the service in
     * the foreground: Android 12+ would not let it return there from the background.
     */
    private fun hold() {
        interrupted = true
        val player = clip ?: return
        val playing =
            try {
                player.isPlaying
            } catch (_: IllegalStateException) {
                false
            }
        if (!playing) return
        main.removeCallbacks(watch)
        player.pause()
        streaming.release()
        onRegained = { goOn(player) }
        session?.publish(PlaybackState.STATE_PLAYING, player)
    }

    private fun regain() {
        interrupted = false
        val action = onRegained
        onRegained = null
        action?.invoke()
    }

    /** The voice goes on from where [hold] stopped it, unless the reader moved to another stretch meanwhile. */
    private fun goOn(player: MediaPlayer) {
        if (player !== clip) return
        try {
            player.start()
        } catch (_: IllegalStateException) {
            failure?.invoke(PlaybackFailure.PLAYBACK)
            return
        }
        stretch?.let { streaming.hold(it.source) }
        applySpeed(player)
        session?.publish(PlaybackState.STATE_PLAYING, player, speed)
        watchEnd()
    }

    /** The reader paused or stopped, which gives the focus up: a later AUDIOFOCUS_GAIN, if any, starts nothing. */
    private fun forgetInterruption() {
        interrupted = false
        onRegained = null
    }

    private fun watchEnd() {
        main.removeCallbacks(watch)
        if (stretch?.end != null) main.post(watch)
    }

    /** Pauses at the end of the stretch unless the callback carried the voice on into the next one. */
    private fun reachEnd(player: MediaPlayer) {
        main.removeCallbacks(watch)
        continued = false
        ended?.invoke()
        if (player !== clip) return
        if (continued) {
            watchEnd()
        } else if (player.isPlaying) {
            player.pause()
        }
    }

    private fun release() {
        main.removeCallbacks(watch)
        // The focus stays held between two stretches, so [interrupted] does too; only the held voice goes.
        onRegained = null
        clip?.release()
        clip = null
        failure = null
        stretch = null
        ended = null
        streaming.release()
    }

    private fun applySpeed(player: MediaPlayer) {
        try {
            if (player.playbackParams.speed == speed) return
            player.playbackParams = PlaybackParams().setSpeed(speed).setPitch(1f)
        } catch (_: IllegalArgumentException) {
            // An audio output that cannot stretch the sound keeps reciting at the pace it has.
        } catch (_: IllegalStateException) {
            // Some of them report it this way.
        }
    }

    private companion object {
        const val BUFFER_TIMEOUT_MILLIS = 100_000L

        /** Up to this much of the next ayah may be heard before the voice stops; it is mostly the pause between. */
        const val WATCH_MILLIS = 40L

        /** The longest sleep between two looks, which bounds how late a pace or position the plan missed is seen. */
        const val LOOK_MILLIS = 1_000L
    }
}

/**
 * A streamed surah needs the Wi-Fi radio awake while the screen is off, which a wake lock does not keep: held only
 * while a stream loads or plays. Android 14 deprecated the mode and ignores it, as it keeps the radio of a
 * foreground media service awake by itself; earlier versions, down to our minSdk 26, still need it.
 */
private class StreamingLock(
    context: Context,
) {
    private val lock =
        context
            .getSystemService(WifiManager::class.java)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "AyWaBayan:streaming")
            .apply { setReferenceCounted(false) }

    fun hold(source: String) {
        if (source.startsWith("https://")) lock.acquire() else release()
    }

    fun release() {
        if (lock.isHeld) lock.release()
    }
}
