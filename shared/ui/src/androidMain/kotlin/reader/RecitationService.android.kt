package com.haithamassoli.aywabayan.ui.reader

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import com.haithamassoli.aywabayan.ui.R
import com.haithamassoli.aywabayan.ui.navigation.openAppIntent
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.recite_background_channel
import com.haithamassoli.aywabayan.ui.resources.recite_background_notice
import com.haithamassoli.aywabayan.ui.resources.recite_mic_listening
import com.haithamassoli.aywabayan.ui.resources.recite_stop_short
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString

private const val LISTENING_NOTICE = 202
private const val CHANNEL = "recitation"
private const val FINISH = "finish"
private const val START_LIMIT_MS = 3000L
private const val WAKE_LIMIT_MS = 3 * 60 * 60 * 1000L

/** Whether a take goes on with the app off the screen: closing its activity would end it. */
fun recitesInBackground(): Boolean = RecitationService.holds

/**
 * Holds the microphone of one take open while the phone is locked or another app is in front («متابعة الاستماع والشاشة
 * مقفلة»): without a foreground service of this type Android hands a recording app silence as soon as it leaves the
 * screen. The take itself stays in [AndroidReciter]; this only keeps the process entitled to it and says so in a
 * notification, whose «إنهاء» leads to the review.
 *
 * Android allows the type only to an app on the screen, so it starts with the take, not when the phone is locked.
 */
internal class RecitationService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val hold = active
        when {
            // The process was started again without its take, which nothing can resume.
            hold == null -> stopSelf(startId)

            intent?.action == FINISH -> hold.finish()

            else -> hold.started.complete(show(hold.notification))
        }
        return START_NOT_STICKY
    }

    private fun show(notification: Notification): Boolean =
        try {
            ServiceCompat.startForeground(
                this,
                LISTENING_NOTICE,
                notification,
                // Known since Android 11, and dropped by ServiceCompat before it.
                if (Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.R
                ) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    0
                },
            )
            true
        } catch (_: IllegalStateException) {
            // The reader left the app in the moment between the tap and the start.
            false
        } catch (_: SecurityException) {
            false
        }

    /** One take's claim on the service. Main thread only. */
    class Hold internal constructor(
        val notification: Notification,
        val finish: () -> Unit,
        private val context: Context,
    ) {
        val started = CompletableDeferred<Boolean>()

        // Released in [end]; the limit is for a take that never ends, longer than reciting several juz takes.
        private val wake =
            context.getSystemService<PowerManager>()?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "aywabayan:recitation",
            )

        internal suspend fun begin(): Boolean {
            active = this
            // Not startForegroundService: the app is on the screen, and that call would crash it if the foreground is
            // refused.
            val intent = Intent(context, RecitationService::class.java)
            val asked =
                try {
                    context.startService(intent) != null
                } catch (_: IllegalStateException) {
                    false
                }
            val held = asked && withTimeoutOrNull(START_LIMIT_MS) { started.await() } == true
            if (held) wake?.acquire(WAKE_LIMIT_MS)
            return held
        }

        fun end() {
            if (wake?.isHeld == true) wake.release()
            if (active !== this) return
            active = null
            context.stopService(Intent(context, RecitationService::class.java))
        }
    }

    companion object {
        // Its context is the application's.
        @SuppressLint("StaticFieldLeak")
        private var active: Hold? = null

        val holds: Boolean get() = active != null

        suspend fun hold(
            context: Context,
            finish: () -> Unit,
        ): Hold {
            val channel =
                NotificationChannel(
                    CHANNEL,
                    getString(Res.string.recite_background_channel),
                    NotificationManager.IMPORTANCE_LOW,
                )
            context.getSystemService<NotificationManager>()?.createNotificationChannel(channel)
            val stop = Intent(context, RecitationService::class.java).setAction(FINISH)
            val open = context.openAppIntent()
            val builder =
                Notification
                    .Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(getString(Res.string.recite_mic_listening))
                    .setContentText(getString(Res.string.recite_background_notice))
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .addAction(
                        Notification.Action
                            .Builder(
                                Icon.createWithResource(context, R.drawable.ic_notification),
                                getString(Res.string.recite_stop_short),
                                PendingIntent.getService(context, 0, stop, PendingIntent.FLAG_IMMUTABLE),
                            ).build(),
                    )
            open?.let {
                builder.setContentIntent(PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }
            return Hold(builder.build(), finish, context)
        }
    }
}
