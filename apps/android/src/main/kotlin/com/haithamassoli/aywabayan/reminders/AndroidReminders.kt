package com.haithamassoli.aywabayan.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import com.haithamassoli.aywabayan.MainActivity
import com.haithamassoli.aywabayan.ui.reminders.ReminderHost
import com.haithamassoli.aywabayan.ui.reminders.Reminders

private const val SETTINGS = "settings"
private const val REQUESTED = "requested"
private const val OPEN = "com.haithamassoli.aywabayan.OPEN_REMINDERS"

internal val Context.reminderPreferences get() = getSharedPreferences("reminders", Context.MODE_PRIVATE)

/** The alarm receiver and widgets can start the process without an activity or a Quran data pack. */
internal class AndroidReminders(
    private val app: Application,
) : ReminderHost {
    private var firstForeground = true
    private var permissions: ReminderPermissions? = null

    fun resume(current: ReminderPermissions) {
        permissions = current
        current.refresh()
        // A force-stop drops the independent widget alarm even if notifications are disabled.
        if (firstForeground) {
            firstForeground = false
            reminderWork { app.refreshWidgets() }
        }
    }

    fun pause(current: ReminderPermissions) {
        if (permissions === current) permissions = null
    }

    fun attach() {
        Reminders.attach(this, app.reminderPreferences.getString(SETTINGS, null).orEmpty())
    }

    override fun save(json: String) {
        app.reminderPreferences.edit { putString(SETTINGS, json) }
        reminderWork {
            app.scheduleNext()
            app.refreshWidgets()
        }
    }

    override fun preview(sound: String) {
        reminderWork { app.previewNotification(sound) }
    }

    override fun requestPermission() {
        permissions?.request()
    }

    override fun requestExactAlarms() {
        permissions?.requestExactAlarms()
    }
}

/** Invoked by controls in Settings. Returning from Android Settings refreshes both grants in onResume. */
internal class ReminderPermissions(
    private val activity: ComponentActivity,
) {
    private val requestNotification =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    fun refresh() {
        Reminders.permission(activity.getSystemService(NotificationManager::class.java).areNotificationsEnabled())
        Reminders.exactAllowed.value = activity.getSystemService(AlarmManager::class.java).exactAllowed()
        // Android drops alarms on force-stop or exact-access revocation. Recover on the next foreground entry.
        if (Reminders.enabled()) {
            val app = activity.application
            reminderWork { app.scheduleNext(deliverDue = true) }
        }
    }

    fun request() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = Manifest.permission.POST_NOTIFICATIONS
            val canAsk =
                !activity.reminderPreferences.getBoolean(REQUESTED, false) ||
                    activity.shouldShowRequestPermissionRationale(permission)
            if (canAsk && activity.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                activity.reminderPreferences.edit { putBoolean(REQUESTED, true) }
                requestNotification.launch(permission)
                return
            }
        }
        activity.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(
                Settings.EXTRA_APP_PACKAGE,
                activity.packageName,
            ),
        )
    }

    fun requestExactAlarms() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val uri = "package:${activity.packageName}".toUri()
            try {
                activity.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri))
            } catch (_: ActivityNotFoundException) {
                // Some devices only expose special permissions on the app's detail page.
                activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
            }
        }
    }
}

internal fun AlarmManager.exactAllowed(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()

internal fun Context.remindersLink(): PendingIntent =
    PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).setAction(OPEN).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

internal fun Intent.openRemindersIfRequested() {
    if (action == OPEN) Reminders.open()
}
