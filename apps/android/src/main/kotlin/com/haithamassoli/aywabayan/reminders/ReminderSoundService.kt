package com.haithamassoli.aywabayan.reminders

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat

private const val NOTIFICATION = "notification"
private const val ID = "id"

/**
 * Keeps the app in the foreground while [AlarmSound] plays the clip of a reminder for a silenced phone. Android 17
 * silences an app in the background unless a foreground service runs, and for alarm audio it asks for nothing more
 * when the app may set exact alarms. The exact alarm that delivers the reminder also lets the app start this service.
 *
 * The reminder is the service's notification. It stays when the clip ends, as an ordinary notification.
 */
internal class ReminderSoundService : Service() {
    private var shown: Pair<Int, Notification>? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val notification = intent?.let { IntentCompat.getParcelableExtra(it, NOTIFICATION, Notification::class.java) }
        // Two reminders can follow each other within a clip. Leave the first one's notification where it is.
        leave()
        if (notification == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val id = intent.getIntExtra(ID, 0)
        // Android 9 and earlier know no service types.
        val typed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val type = if (typed) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, id, notification, type)
        shown = id to notification
        intent.data?.let { AlarmSound.play(this, it) }
        AlarmSound.whenQuiet {
            leave()
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    /**
     * A detached notification keeps the flags of the service, and «مسح الكل» passes it by. Post it again as an ordinary
     * one, unless the reader dismissed it meanwhile. It alerts only once, so it stays quiet.
     */
    private fun leave() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        val (id, notification) = shown ?: return
        shown = null
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.activeNotifications.any { it.id == id && it.tag == null }) manager.notify(id, notification)
    }
}

/** Returns false when Android does not let the app start the service, as after an inexact alarm. */
internal fun Context.showWithSound(
    id: Int,
    notification: Notification,
    sound: Uri,
): Boolean {
    val intent =
        Intent(this, ReminderSoundService::class.java)
            .setData(sound)
            .putExtra(NOTIFICATION, notification)
            .putExtra(ID, id)
    return try {
        startForegroundService(intent)
        true
    } catch (e: IllegalStateException) {
        // ForegroundServiceStartNotAllowedException (Android 12) is an IllegalStateException.
        Log.w("ReminderSound", "Could not start the reminder sound in the foreground", e)
        false
    }
}
