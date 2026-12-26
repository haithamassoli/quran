package com.haithamassoli.aywabayan.reminders

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import com.haithamassoli.aywabayan.MainActivity
import com.haithamassoli.aywabayan.reading.AndroidReadingWidgets
import com.haithamassoli.aywabayan.ui.reminders.AlarmAccess
import com.haithamassoli.aywabayan.ui.reminders.BackgroundAccess
import com.haithamassoli.aywabayan.ui.reminders.LocationProblem
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.reminders.ReminderHost
import com.haithamassoli.aywabayan.ui.reminders.ReminderKind
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import org.koin.core.context.GlobalContext

private const val SETTINGS = "settings"
private const val WESTERN = "westernDigits"
private const val REQUESTED = "requested"
private const val LOCATION_REQUESTED = "locationRequested"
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
        // A force-stop drops the independent widget alarms even if notifications are disabled.
        if (firstForeground) {
            firstForeground = false
            reminderWork {
                app.refreshWidgets()
                GlobalContext.get().get<AndroidReadingWidgets>().turnDay()
            }
        }
    }

    fun pause(current: ReminderPermissions) {
        if (permissions === current) permissions = null
    }

    fun attach() {
        ReminderDigits.attach(app.reminderPreferences.getBoolean(WESTERN, false)) { western ->
            // The widgets are drawn again by their looks (AndroidWidgetLooks), which are saved with every such choice.
            app.reminderPreferences.edit { putBoolean(WESTERN, western) }
        }
        Reminders.tasbih.update(app.tasbihCount)
        Reminders.attach(this, app.reminderPreferences.getString(SETTINGS, null).orEmpty())
        // Without an activity nothing can ask; a refresh with access already granted still finds the phone.
        Reminders.location.attach { prompt ->
            permissions?.requestLocation(prompt)
                ?: app.locateIfAllowed(fresh = prompt)
        }
    }

    override fun save(json: String) {
        app.reminderPreferences.edit { putString(SETTINGS, json) }
        reminderWork {
            app.scheduleNext()
            app.refreshWidgets()
        }
    }

    override fun incrementTasbih() {
        reminderWork { app.incrementTasbih() }
    }

    override fun preview(
        sound: String,
        kind: ReminderKind,
        overSilent: Boolean,
    ) {
        reminderWork { app.previewNotification(sound, kind, overSilent) }
    }

    override fun showTasbih(visible: Boolean) {
        // iOS only. Without a report the settings never offer it here.
    }

    override fun requestPermission() {
        permissions?.request()
    }

    override fun openBackgroundSettings() {
        permissions?.openBackgroundSettings()
    }

    override fun requestExactAlarms() {
        permissions?.requestExactAlarms()
    }

    override fun requestAlarmAccess() {
        // iOS only. A notification channel plays at alarm volume without further access.
        Reminders.alarms.report(AlarmAccess.ALLOWED)
    }
}

/** Invoked by controls in Settings. Returning from Android Settings refreshes both grants in onResume. */
internal class ReminderPermissions(
    private val activity: ComponentActivity,
) {
    private val requestNotification =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    private val requestCoarseLocation =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                activity.application.locateIfAllowed(
                    fresh = true,
                )
            } else {
                Reminders.location.failed(LocationProblem.DENIED)
            }
        }

    fun refresh() {
        Reminders.permission(
            activity.getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
            activity.backgroundAccess(),
        )
        Reminders.exactAllowed.value = activity.getSystemService(AlarmManager::class.java).exactAllowed()
        Reminders.location.refresh(System.currentTimeMillis())
        // Android drops alarms on force-stop or exact-access revocation. Recover on the next foreground entry.
        if (Reminders.enabled) {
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
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        openSettings(intent.putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName))
    }

    /**
     * Android shows its dialog twice at most. After a second refusal only the app's settings can grant it, so a tap
     * on «موقع الجهاز» opens them instead of doing nothing.
     */
    fun requestLocation(prompt: Boolean) {
        val permission = Manifest.permission.ACCESS_COARSE_LOCATION
        when {
            activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED -> {
                activity.application.locateIfAllowed(fresh = prompt)
            }

            !prompt -> {
                Reminders.location.failed(LocationProblem.DENIED)
            }

            activity.reminderPreferences.getBoolean(LOCATION_REQUESTED, false) &&
                !activity.shouldShowRequestPermissionRationale(permission) -> {
                Reminders.location.failed(LocationProblem.DENIED)
                openBackgroundSettings()
            }

            else -> {
                activity.reminderPreferences.edit { putBoolean(LOCATION_REQUESTED, true) }
                requestCoarseLocation.launch(permission)
            }
        }
    }

    fun openBackgroundSettings() {
        // Show the app's battery controls without requesting exemption from Doze.
        activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
    }

    private val packageUri get() = "package:${activity.packageName}".toUri()

    private fun openSettings(intent: Intent) {
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            openBackgroundSettings()
        }
    }

    fun requestExactAlarms() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri))
        }
    }
}

private fun Context.backgroundAccess(): BackgroundAccess {
    val manager = getSystemService(ActivityManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && manager.isBackgroundRestricted) {
        return BackgroundAccess.RESTRICTED
    }
    val exempt = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    return if (exempt) BackgroundAccess.AVAILABLE else BackgroundAccess.OPTIMIZED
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
