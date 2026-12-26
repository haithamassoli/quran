package com.haithamassoli.aywabayan.reading

import android.app.AlarmManager
import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.Condition
import android.service.notification.ZenPolicy
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.icons.AndroidAppIcons
import com.haithamassoli.aywabayan.reminders.reminderIntent
import com.haithamassoli.aywabayan.reminders.reminderWork
import com.haithamassoli.aywabayan.shortcuts.LinkActivity
import com.haithamassoli.aywabayan.ui.reader.DoNotDisturbHost
import org.koin.core.context.GlobalContext
import java.util.concurrent.TimeUnit
import com.haithamassoli.aywabayan.ui.R as UiR

/** The alarm that finds silence left on by a process that ended while reading (ReminderReceiver). */
internal const val CHECK_DO_NOT_DISTURB = "checkDoNotDisturb"

private val CHECK_EVERY = TimeUnit.MINUTES.toMillis(15)
private const val TAG = "DoNotDisturb"

/**
 * Tells the app's rule from any other it may own. A rule that exists is used as it is: when what [policy] lets through
 * changes, give the new rule another address and remove the one with this.
 */
private val CONDITION: Uri = "condition://com.haithamassoli.aywabayan/reading".toUri()

/** [AndroidDoNotDisturb.check] where the phone has it. Called on the queue of the reminders. */
internal fun checkDoNotDisturb() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) GlobalContext.get().get<AndroidDoNotDisturb>().check()
}

/**
 * «عدم الإزعاج أثناء القراءة» as a rule of the app's own (AutomaticZenRule), which the system lists as «قراءة القرآن»
 * and turns on and off for the app. The system adds the rules together and the strictest wins, so silence the owner
 * turned on stays as it was, during the reading and after it. When they turn this rule off by hand the system keeps it
 * off until the next [start].
 *
 * The system keeps a rule on after the process that turned it on is gone. A crash while reading would leave the phone
 * silent, so an alarm goes with the rule, and every new process looks too ([check]).
 *
 * The calls to the system run one after another on the queue of the reminders, off the main thread.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class AndroidDoNotDisturb(
    private val context: Context,
    private val icons: AndroidAppIcons,
) : DoNotDisturbHost {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val alarms = context.getSystemService(AlarmManager::class.java)

    /**
     * The mushafs on screen. More than one only while an activity takes over from another in this process: the new one
     * starts before the old one stops, which must not end the silence of the page now open. Changed on main.
     */
    @Volatile
    private var open = 0

    override fun allowed(): Boolean = manager.isNotificationPolicyAccessGranted

    override fun openAccess() {
        val list = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        try {
            icons.visitsAnother()
            context.startActivity(list.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            // Some devices have no such screen, and then no other way to allow it.
            Log.w(TAG, "No settings for the access to Do Not Disturb", e)
        }
    }

    override fun start() {
        open++
        reminderWork {
            withAccess {
                // Armed first: a process that ends between the two leaves an alarm that finds nothing to do.
                armCheck()
                // Null when the system could not create it, as documented and not annotated.
                val id: String? = id() ?: manager.addAutomaticZenRule(context.readingRule())
                if (id != null) setRule(id, on = true)
            }
        }
    }

    override fun stop() {
        open--
        if (open == 0) reminderWork { withAccess { end() } }
    }

    override fun remove() {
        reminderWork { withAccess { id()?.let(manager::removeAutomaticZenRule) } }
    }

    /** Ends silence that no open page asks for, and looks again later while one does. Called on that queue. */
    fun check() {
        withAccess { if (open > 0) armCheck() else end() }
    }

    private fun end() {
        id()?.let { setRule(it, on = false) }
        // Last, so that the alarm is still there if the process ends before the rule is off.
        alarms.cancel(context.reminderIntent(CHECK_DO_NOT_DISTURB))
    }

    private fun armCheck() {
        alarms.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + CHECK_EVERY,
            context.reminderIntent(CHECK_DO_NOT_DISTURB),
        )
    }

    // TooGenericExceptionCaught: access can be taken back between the check and the call (SecurityException), and the
    // system refuses a rule with exceptions of several kinds that it does not document. Nothing above catches them, so
    // one would close the app each time the mushaf opens, over a notification that was not silenced.
    @Suppress("TooGenericExceptionCaught")
    private fun withAccess(change: () -> Unit) {
        if (!allowed()) return
        try {
            change()
        } catch (e: RuntimeException) {
            Log.w(TAG, "The system refused a change of Do Not Disturb", e)
        }
    }

    /** Asked of the system each time: the owner can delete the rule, and a stored ID could come from another phone. */
    private fun id(): String? =
        manager.automaticZenRules.entries
            .firstOrNull { it.value.conditionId == CONDITION }
            ?.key

    private fun setRule(
        id: String,
        on: Boolean,
    ) {
        val state = if (on) Condition.STATE_TRUE else Condition.STATE_FALSE
        val summary = context.getString(R.string.do_not_disturb_trigger)
        manager.setAutomaticZenRuleState(id, Condition(CONDITION, summary, state))
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun Context.readingRule(): AutomaticZenRule {
    val name = getString(R.string.do_not_disturb_rule)
    // The system asks for the activity where the rule is set up, and opens it from the rule's own page.
    val activity = ComponentName(this, LinkActivity::class.java)
    val filter = NotificationManager.INTERRUPTION_FILTER_PRIORITY
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        return AutomaticZenRule(name, null, activity, CONDITION, policy(), filter, true)
    }
    return AutomaticZenRule
        .Builder(name, CONDITION)
        .setConfigurationActivity(activity)
        .setZenPolicy(policy())
        .setInterruptionFilter(filter)
        .setType(AutomaticZenRule.TYPE_IMMERSIVE)
        .setIconResId(UiR.drawable.ic_notification)
        .setTriggerDescription(getString(R.string.do_not_disturb_trigger))
        .build()
}

/**
 * What an app sends waits in the shade without a sound or a banner over the page. Calls get through, whoever calls,
 * and so do alarms, the recitation, the sounds and vibration of touch, and what the owner lets override Do Not Disturb in
 * the system settings.
 */
@RequiresApi(Build.VERSION_CODES.Q)
private fun policy(): ZenPolicy =
    ZenPolicy
        .Builder()
        .allowCalls(ZenPolicy.PEOPLE_TYPE_ANYONE)
        .allowRepeatCallers(true)
        .allowAlarms(true)
        .allowMedia(true)
        .allowSystem(true)
        .allowMessages(ZenPolicy.PEOPLE_TYPE_NONE)
        .allowReminders(false)
        .allowEvents(false)
        .showPeeking(false)
        .showFullScreenIntent(false)
        .showLights(false)
        .showInNotificationList(true)
        .apply {
            // Left unsaid, the phone's own choice stands, which lets the chats marked as priority through.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                allowConversations(ZenPolicy.CONVERSATION_SENDERS_NONE)
            }
        }.build()
