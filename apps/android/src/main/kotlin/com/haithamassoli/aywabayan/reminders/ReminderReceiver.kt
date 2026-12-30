package com.haithamassoli.aywabayan.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.haithamassoli.aywabayan.reading.AndroidReadingWidgets
import com.haithamassoli.aywabayan.reading.CHECK_DO_NOT_DISTURB
import com.haithamassoli.aywabayan.reading.WIRD_ADD
import com.haithamassoli.aywabayan.reading.addToWird
import com.haithamassoli.aywabayan.reading.checkDoNotDisturb
import com.haithamassoli.aywabayan.reading.deliverWird
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

private const val DELIVER = "deliver"
private const val PENDING = "pending"
internal const val UPDATE_WIDGETS = "widgets"
internal const val TURN_DAY = "turnDay"
internal const val INCREMENT = "increment"

// Serialise changes to the pending alarm and the counter, including rapid taps or permission changes.
// No thread is held while idle. goAsync keeps the process alive until the receiver finishes.
// Work that suspends, as drawing the ayah or answering for the wird does, lets the next run meanwhile.
private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

internal fun reminderWork(block: suspend () -> Unit) {
    reminderJob(block)
}

/** [reminderWork] for the one who must wait until it is done: a broadcast that ends with it. */
internal fun reminderJob(block: suspend () -> Unit): Job = work.launch { block() }

internal fun BroadcastReceiver.receive(block: suspend () -> Unit) {
    val result = goAsync()
    reminderWork {
        try {
            block()
        } finally {
            // A reminder for a silenced phone plays its clip in this process. Stay alive until it ends.
            AlarmSound.whenQuiet(result::finish)
        }
    }
}

internal class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        receive {
            val action = intent.action.orEmpty()
            when {
                action.startsWith(WIRD_ANSWER) -> {
                    context.answerWird(action.removePrefix(WIRD_ANSWER), intent)
                }

                action == WIRD_ADD -> {
                    addToWird(intent)
                }

                action == INCREMENT -> {
                    context.incrementTasbih()
                }

                action == UPDATE_WIDGETS -> {
                    context.refreshWidgets()
                }

                action == TURN_DAY -> {
                    GlobalContext.get().get<AndroidReadingWidgets>().turnDay()
                }

                action == CHECK_DO_NOT_DISTURB -> {
                    checkDoNotDisturb()
                }

                action == DELIVER -> {
                    context.scheduleNext(deliverDue = true)
                }

                // Rebuild against the new clock on boot, update, time changes and exact-alarm grants.
                else -> {
                    context.scheduleNext()
                    context.refreshWidgets()
                    GlobalContext.get().get<AndroidReadingWidgets>().turnDay()
                    if (action == Intent.ACTION_MY_PACKAGE_REPLACED) deliverWird(context)
                }
            }
        }
    }
}

internal fun Context.reminderIntent(action: String): PendingIntent =
    PendingIntent.getBroadcast(
        this,
        0,
        Intent(this, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE,
    )

/** Schedule only the next instant. Group simultaneous events and skip obsolete alerts after long delays. */
internal suspend fun Context.scheduleNext(deliverDue: Boolean = false) {
    val alarms = getSystemService(AlarmManager::class.java)
    val operation = reminderIntent(DELIVER)
    val plan =
        if (Reminders.enabled && getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            val pending = if (deliverDue) reminderPreferences.getLong(PENDING, 0L) else null
            planAlarm(System.currentTimeMillis(), pending, Reminders::events)
        } else {
            AlarmPlan()
        }
    if (plan.next == null) {
        alarms.cancel(operation)
    } else {
        alarms.scheduleNotification(plan.next, operation)
    }
    reminderPreferences.edit { putLong(PENDING, plan.next ?: 0L) }
    plan.due.forEach { showReminder(it) }
}

private fun AlarmManager.scheduleNotification(
    at: Long,
    operation: PendingIntent,
) {
    if (exactAllowed()) {
        try {
            setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
            return
        } catch (_: SecurityException) {
            // Access can change between checking and setting the alarm. Use the same inexact fallback.
        }
    }
    setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
}
