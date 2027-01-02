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
import android.media.MediaPlayer
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.graphics.scale
import com.haithamassoli.aywabayan.ui.R
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_next
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_previous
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
private const val COMMAND = "command"
private const val WIDGET_REQUESTS = 100

/**
 * Only an explicit user action starts playback: a button of the app, of the system's media controls, of a home-screen
 * widget or of a car. A cold process has no controller to resume, so never restart the service on its own. All connections
 * between the service and player are confined to the main looper.
 *
 * A widget's button starts this service in the foreground itself (Android lets a widget's tap do that from the
 * background, where the app could not), and its process may have just started for it: the controller has yet to
 * restore where the reader left off and to open a session. Until then the service holds the foreground with a plain
 * notification, which the session's replaces when it attaches.
 *
 * Nothing outside the app reaches it: cars and the system's media controls bind to [RecitationLibraryService], and
 * their commands come here only through the session, as the app's own do.
 */
internal class ListeningService : Service() {
    private val scope = MainScope()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = WeakReference(this)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val command =
            intent?.getStringExtra(COMMAND)?.let { name ->
                RecitationCommand.entries.find { it.name == name }
            }
        val session = active?.get()
        when {
            command != null -> {
                if (session == null) holdForeground() else session.attach(this)
                scope.launch {
                    attempt {
                        RecitationRemote.perform(command)
                        RecitationRemote.awaitLoaded()
                    }
                    settle(startId)
                }
            }

            // The recitation was closed before Android delivered its request for the foreground. The request still
            // has to be answered, or the system ends the app.
            session == null && intent?.action == null -> {
                holdForeground()
                settle(startId)
            }

            // A button of a notification whose recitation is gone.
            session == null -> {
                stopSelf(startId)
            }

            else -> {
                session.attach(this)
                when (intent?.action) {
                    PREVIOUS -> session.remote.previous()
                    NEXT -> session.remote.next()
                    TOGGLE -> if (session.paused) session.remote.play() else session.remote.pause()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        if (running?.get() === this) running = null
        active?.get()?.detach(this)
        super.onDestroy()
    }

    /**
     * The session the command opened takes the foreground over. A pause that found nothing playing, or an ayah that
     * failed to load, leaves none: the placeholder notification must not stay behind.
     */
    private fun settle(startId: Int) {
        val session = active?.get()
        if (session != null) {
            session.attach(this)
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
    }

    private fun holdForeground() {
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(listeningChannel(this))
        val notification =
            Notification
                .Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(applicationInfo.loadLabel(packageManager))
                .setOnlyAlertOnce(true)
                .build()
        startForeground(NOW_PLAYING, notification)
    }

    companion object {
        var active: WeakReference<AndroidSession>? = null

        /** The service while it runs, so a session opened for a widget's command attaches to it directly. */
        var running: WeakReference<ListeningService>? = null
    }
}

private fun listeningChannel(context: Context) =
    NotificationChannel(
        CHANNEL,
        context.applicationInfo.loadLabel(context.packageManager),
        NotificationManager.IMPORTANCE_LOW,
    )

/**
 * Starts the service in the foreground with [command], for a widget's button: a tap on a widget may start a foreground
 * service from the background.
 */
fun recitationCommandIntent(
    context: Context,
    command: RecitationCommand,
): PendingIntent {
    val intent = Intent(context, ListeningService::class.java).putExtra(COMMAND, command.name)
    // One request code per command: PendingIntents that differ only in their extras would be the same one.
    return PendingIntent.getForegroundService(
        context,
        WIDGET_REQUESTS + command.ordinal,
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/**
 * The notification, the foreground and the system's media controls of what is heard, the recitation or «الإذاعة»
 * ([PlaybackTurn]): one at a time, and the next one takes the service over from the one before.
 *
 * TooManyFunctions is suppressed: what the players tell and what the service asks are about the same session.
 */
@Suppress("TooManyFunctions")
internal class AndroidSession(
    private val context: Context,
    val remote: TransportControls,
) {
    private val media = RecitationMedia.session(context)
    private val serviceIntent = Intent(context, ListeningService::class.java)
    private val scope = MainScope()
    private var service: ListeningService? = null
    private var starting = false
    private var pending: ((Boolean) -> Unit)? = null
    private var mediaId = ""
    private var title = ""
    private var artist = ""
    private var state = PlaybackState.STATE_NONE
    private var position = 0L
    private var speed = 0f
    private var duration: Long? = null
    private var live = false
    private var seekable = false
    private var artwork: Bitmap? = null
    private var artworkPng: ByteArray? = null

    /** The notification's own copy: Android 8.0 sends a large icon at full size, past what a binder call carries. */
    private var icon: Bitmap? = null
    private var labels: ActionLabels? = null
    var paused = false
        private set

    init {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(listeningChannel(context))
        ListeningService.active = WeakReference(this)
        // Android 13+ builds the controls from PlaybackState. Older systems use notification actions.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            scope.launch {
                labels =
                    ActionLabels(
                        getString(Res.string.listening_previous),
                        getString(Res.string.listening_play),
                        getString(Res.string.listen_pause),
                        getString(Res.string.listening_next),
                    )
                update()
            }
        }
    }

    /**
     * @param mediaId what it is, for a car that shows which row of its lists is heard.
     * @param live it is broadcast now and has no end.
     * @param seekable its place may be chosen ([TransportControls.seekTo]).
     */
    fun prepare(
        title: String,
        artist: String,
        mediaId: String,
        live: Boolean = false,
        seekable: Boolean = false,
    ) {
        this.mediaId = mediaId
        this.title = title
        this.artist = artist
        this.live = live
        this.seekable = seekable
        publish(PlaybackState.STATE_BUFFERING)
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

    /** Paused, the voice will go on at [position] instead, in the ayah that [title] says. */
    fun waitAt(
        title: String,
        position: Long,
    ) {
        this.title = title
        publish(PlaybackState.STATE_PAUSED, position, duration)
    }

    /** What the station says it broadcasts now. */
    fun describe(artist: String) {
        if (this.artist == artist) return
        this.artist = artist
        RecitationMedia.player.show(nowPlaying)
        update()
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
        if (paused) publish(PlaybackState.STATE_BUFFERING)
        if (service != null) {
            action(true)
        } else {
            pending = action
            requestService()
        }
    }

    fun publish(
        state: Int,
        player: MediaPlayer?,
        speed: Float = 0f,
    ) = publish(state, player?.currentPosition?.toLong() ?: 0L, player?.duration?.toLong(), speed)

    /** @param speed how fast the system moves its progress bar by itself. */
    fun publish(
        state: Int,
        position: Long = 0L,
        duration: Long? = null,
        speed: Float = 0f,
    ) {
        pending = null
        paused = state == PlaybackState.STATE_PAUSED
        this.state = state
        this.speed = speed
        this.duration = duration
        this.position = position
        RecitationMedia.player.show(nowPlaying)
        update()
    }

    /**
     * The surah's cover for the system's controls: the notification, the lock screen and the media player of quick
     * settings, which on Android 13 and later fills its card with it and takes its colours from it. Null while the
     * new surah's cover is drawn, so the previous one never sits beside the new title.
     */
    fun showArtwork(
        bitmap: Bitmap?,
        png: ByteArray?,
    ) {
        if (artwork === bitmap) return
        artwork = bitmap
        artworkPng = png
        icon = bitmap?.scale(ICON_PIXELS, ICON_PIXELS)
        RecitationMedia.player.show(nowPlaying)
        update()
    }

    /**
     * The service ends only once nothing else began at the same time: a voice that takes the turn of another opens its
     * session right after this, and would attach to a service on its way out, which Android may not let it start again.
     */
    fun close() {
        scope.cancel()
        pending = null
        val host = service
        service = null
        if (ListeningService.active?.get() === this) ListeningService.active = null
        Handler(Looper.getMainLooper()).post {
            if (ListeningService.active?.get() != null) return@post
            host?.stopForeground(Service.STOP_FOREGROUND_REMOVE)
            // Stopping a service that was asked for the foreground and has not taken it yet crashes the app. That one
            // finds no session once it starts, and stops itself.
            if (!starting) context.stopService(serviceIntent)
            context.getSystemService(NotificationManager::class.java).cancel(NOW_PLAYING)
            // The session stays for the car's lists and what is heard next; with nothing to show, no controls remain.
            RecitationMedia.player.show(null)
        }
    }

    /** What the system's media controls and a car show: what the notification shows. */
    private val nowPlaying
        get() =
            NowPlaying(
                mediaId = mediaId,
                title = title,
                artist = artist,
                artwork = artworkPng,
                loading = state == PlaybackState.STATE_BUFFERING,
                playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING,
                held = state == PlaybackState.STATE_PLAYING && speed == 0f,
                positionMillis = position,
                durationMillis = duration,
                speed = speed,
                live = live,
                seekable = seekable,
                hasPrevious = remote.hasPrevious,
                hasNext = remote.hasNext,
            )

    private fun requestService() {
        if (starting) return
        // Already in the foreground for a widget's command, which a process in the background could not start again.
        ListeningService.running?.get()?.let {
            attach(it)
            return
        }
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
        val style = Notification.MediaStyle().setMediaSession(RecitationMedia.token(context))
        val builder =
            Notification
                .Builder(context, CHANNEL)
                // The app's mark, as on the reminders: the play/pause state is in the actions below.
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(artist)
                .setLargeIcon(icon)
                .setContentIntent(media.sessionActivity)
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
    }
}

private data class ActionLabels(
    val previous: String,
    val play: String,
    val pause: String,
    val next: String,
)
