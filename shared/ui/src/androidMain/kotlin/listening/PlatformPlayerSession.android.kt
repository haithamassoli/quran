package com.haithamassoli.aywabayan.ui.listening

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.graphics.scale
import com.haithamassoli.aywabayan.ui.R
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_next_surah
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_previous_surah
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import java.lang.ref.WeakReference

private const val NOW_PLAYING = 201
private const val CHANNEL = "listening"
private const val PREVIOUS = "previous"
private const val TOGGLE = "toggle"
private const val NEXT = "next"

/**
 * Only an explicit user action starts playback. A cold process has no controller to resume, so never restart
 * the service on its own. All connections between the service and player are confined to the main looper.
 */
internal class ListeningService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val session = active?.get()
        if (session == null) {
            stopSelf(startId)
        } else {
            session.attach(this)
            when (intent?.action) {
                PREVIOUS -> session.remote.previousSurah()
                NEXT -> session.remote.nextSurah()
                TOGGLE -> if (session.paused) session.remote.play() else session.remote.pause()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        active?.get()?.detach(this)
        super.onDestroy()
    }

    companion object {
        var active: WeakReference<AndroidSession>? = null
    }
}

internal class AndroidSession(
    private val context: Context,
    val remote: RemoteControls,
) {
    private val media = MediaSession(context, CHANNEL)
    private val serviceIntent = Intent(context, ListeningService::class.java)
    private val scope = MainScope()
    private var service: ListeningService? = null
    private var starting = false
    private var pending: ((Boolean) -> Unit)? = null
    private var title = ""
    private var artist = ""
    private var duration: Long? = null
    private var artwork: Bitmap? = null

    /** The notification's own copy: Android 8.0 sends a large icon at full size, past what a binder call carries. */
    private var icon: Bitmap? = null
    private var labels: ActionLabels? = null
    var paused = false
        private set

    init {
        val channel =
            NotificationChannel(
                CHANNEL,
                context.applicationInfo.loadLabel(context.packageManager),
                NotificationManager.IMPORTANCE_LOW,
            )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        media.setCallback(Transport(remote))
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            media.setSessionActivity(PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE))
        }
        media.isActive = true
        ListeningService.active = WeakReference(this)
        // Android 13+ builds the controls from PlaybackState. Older systems use notification actions.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            scope.launch {
                labels =
                    ActionLabels(
                        getString(Res.string.listening_previous_surah),
                        getString(Res.string.listening_play),
                        getString(Res.string.listen_pause),
                        getString(Res.string.listening_next_surah),
                    )
                update()
            }
        }
    }

    fun prepare(
        title: String,
        artist: String,
    ) {
        this.title = title
        this.artist = artist
        publish(PlaybackState.STATE_BUFFERING, null)
        if (service == null) requestService()
    }

    /** The voice went on into the next ayah of the same file: only the title changes. */
    fun retitle(
        title: String,
        player: MediaPlayer,
        speed: Float,
    ) {
        this.title = title
        publish(PlaybackState.STATE_PLAYING, player, speed)
    }

    fun attach(service: ListeningService) {
        starting = false
        this.service = service
        update()
        val callback = pending
        pending = null
        callback?.invoke(this.service != null)
    }

    fun detach(service: ListeningService) {
        if (this.service === service) this.service = null
    }

    fun whenForeground(action: (Boolean) -> Unit) {
        if (paused) publish(PlaybackState.STATE_BUFFERING, null)
        if (service != null) {
            action(true)
        } else {
            pending = action
            requestService()
        }
    }

    /** @param speed how fast the system moves its progress bar by itself. */
    fun publish(
        state: Int,
        player: MediaPlayer?,
        speed: Float = 0f,
    ) {
        pending = null
        paused = state == PlaybackState.STATE_PAUSED
        duration = player?.duration?.toLong()
        media.setMetadata(nowPlaying(title, artist, duration, artwork))
        media.setPlaybackState(
            PlaybackState
                .Builder()
                .setActions(ACTIONS)
                .setState(
                    state,
                    player?.currentPosition?.toLong() ?: 0L,
                    speed,
                ).build(),
        )
        update()
    }

    /**
     * The surah's cover for the system's controls: the notification, the lock screen and the media player of quick
     * settings, which on Android 13 and later fills its card with it and takes its colours from it. Null while the
     * new surah's cover is drawn, so the previous one never sits beside the new title.
     */
    fun showArtwork(bitmap: Bitmap?) {
        if (artwork === bitmap) return
        artwork = bitmap
        icon = bitmap?.scale(ICON_PIXELS, ICON_PIXELS)
        media.setMetadata(nowPlaying(title, artist, duration, artwork))
        update()
    }

    fun close() {
        scope.cancel()
        pending = null
        ListeningService.active = null
        service?.stopForeground(Service.STOP_FOREGROUND_REMOVE)
        context.stopService(serviceIntent)
        context.getSystemService(NotificationManager::class.java).cancel(NOW_PLAYING)
        service = null
        media.release()
    }

    private fun requestService() {
        if (starting) return
        try {
            starting = context.startForegroundService(serviceIntent) != null
        } catch (_: IllegalStateException) {
            starting = false
        }
        if (!starting) {
            // The user may have backgrounded the app before Android received the request.
            val callback = pending
            pending = null
            callback?.invoke(false)
        }
    }

    private fun update() {
        val host = service ?: return
        val style = Notification.MediaStyle().setMediaSession(media.sessionToken)
        val builder =
            Notification
                .Builder(context, CHANNEL)
                // The app's mark, as on the reminders: the play/pause state is in the actions below.
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(artist)
                .setLargeIcon(icon)
                .setContentIntent(media.controller.sessionActivity)
                .setStyle(style)
                .setOnlyAlertOnce(true)
                .setOngoing(!paused)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
        labels?.let {
            builder.addAction(action(android.R.drawable.ic_media_previous, it.previous, PREVIOUS))
            builder.addAction(
                if (paused) {
                    action(android.R.drawable.ic_media_play, it.play, TOGGLE)
                } else {
                    action(android.R.drawable.ic_media_pause, it.pause, TOGGLE)
                },
            )
            builder.addAction(action(android.R.drawable.ic_media_next, it.next, NEXT))
            style.setShowActionsInCompactView(0, 1, 2)
        }
        try {
            host.startForeground(NOW_PLAYING, builder.build())
            if (paused) host.stopForeground(Service.STOP_FOREGROUND_DETACH)
        } catch (_: IllegalStateException) {
            // A paused service can lose its foreground exemption while the device is locked.
            detach(host)
            host.stopSelf()
        }
    }

    private fun action(
        icon: Int,
        text: String,
        command: String,
    ): Notification.Action {
        val intent = Intent(serviceIntent).setAction(command)
        val target = PendingIntent.getService(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(Icon.createWithResource(context, icon), text, target).build()
    }

    private companion object {
        const val ICON_PIXELS = 256
        const val ACTIONS =
            PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SKIP_TO_NEXT
    }
}

/** What the system shows of the recitation: the surah and ayah, the reciter, and the surah's cover once drawn. */
private fun nowPlaying(
    title: String,
    artist: String,
    duration: Long?,
    artwork: Bitmap?,
): MediaMetadata {
    val metadata =
        MediaMetadata
            .Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
    duration?.let { metadata.putLong(MediaMetadata.METADATA_KEY_DURATION, it) }
    artwork?.let {
        metadata.putBitmap(MediaMetadata.METADATA_KEY_ART, it)
        metadata.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it)
    }
    return metadata.build()
}

private data class ActionLabels(
    val previous: String,
    val play: String,
    val pause: String,
    val next: String,
)

private class Transport(
    private val remote: RemoteControls,
) : MediaSession.Callback() {
    override fun onPlay() = remote.play()

    override fun onPause() = remote.pause()

    override fun onSkipToPrevious() = remote.previousSurah()

    override fun onSkipToNext() = remote.nextSurah()
}
