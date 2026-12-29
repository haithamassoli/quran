package com.haithamassoli.aywabayan.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.reading.AndroidWirdWidgets
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.wird.WirdCenter
import com.haithamassoli.aywabayan.ui.wird.WirdReply
import org.koin.core.context.GlobalContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import com.haithamassoli.aywabayan.ui.R as UiR

/*
 * The notification of «وردي» and the answers given to it, with the app maybe not running: each answer is a broadcast to
 * ReminderReceiver, which hands it to WirdCenter and puts what comes back in the notification's place.
 */

/**
 * The one place of the notification about [part] of the wirds. Not its title, as the other reminders have: a reply has
 * another title, and must take the place of the reminder it answers and of no other. One of a version that knew no
 * parts has none.
 */
internal fun wirdTag(part: String) = if (part.isEmpty()) "wird" else "wird:$part"

/** Followed by the [WirdAnswer.id]: an action each, so that Android keeps a pending intent for each button. */
internal const val WIRD_ANSWER = "com.haithamassoli.aywabayan.WIRD_ANSWER:"

private const val EXTRA_DAY = "day"
private const val EXTRA_UNDO = "undo"
private const val EXTRA_PART = "part"

/** A reply was asked for by a tap; it makes no sound, whatever the reminder's channel does. */
private const val ANSWERED = "wird_answered"

/** At least this long, for a reply to a reminder of a day that has just ended. */
private val SHORTEST = TimeUnit.MINUTES.toMillis(15)

/**
 * What a notification of the wird holds, told apart from how Android draws it: the reminder itself, or the reply to
 * one of its answers, which carries the [undo] of what was just done to its buttons.
 */
internal data class WirdNotice(
    val title: String,
    val body: String,
    val day: Int,
    val answers: List<WirdAnswer>,
    val undo: String?,
    val part: String,
)

internal fun ReminderEvent.wirdNotice() = WirdNotice(title, body, wirdDay, answers, undo = null, wirdPart)

internal fun WirdReply.notice(part: String) = WirdNotice(title, body, day, answers, undo.ifEmpty { null }, part)

/**
 * How long the notification about [day] stays: until the end of that day where the phone is, as the reminder means it
 * for the whole day. A reply to yesterday's, given after midnight, still stays a moment.
 */
internal fun wirdTimeout(
    day: Int,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long {
    val end =
        LocalDate
            .ofEpochDay(day + 1L)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    return maxOf(end - now, SHORTEST)
}

/** A button for each of the notice's answers, with the day and the undo they are about. */
internal suspend fun Context.addAnswers(
    builder: Notification.Builder,
    notice: WirdNotice,
) {
    val center = GlobalContext.get().get<WirdCenter>()
    for (answer in notice.answers) {
        val intent =
            Intent(this, ReminderReceiver::class.java)
                .setAction(WIRD_ANSWER + answer.id)
                // Android compares pending intents without their extras: two notifications at once would share one.
                .setData(Uri.fromParts("wird", notice.part, null))
                .putExtra(EXTRA_DAY, notice.day)
                .putExtra(EXTRA_UNDO, notice.undo)
                .putExtra(EXTRA_PART, notice.part)
        // Updated, so that the undo of the last reply is the one a tap sends.
        val tap =
            PendingIntent.getBroadcast(
                this,
                answer.ordinal,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        builder.addAction(Notification.Action.Builder(null as Icon?, center.label(answer), tap).build())
    }
}

/**
 * Takes the [answer] given to the notification: the record and the widget first, then the reply in the reminder's
 * place, or nothing when the answer leaves nothing to say. Runs in the broadcast, which waits for all of it.
 */
internal suspend fun Context.answerWird(
    answer: String,
    intent: Intent,
) {
    val koin = GlobalContext.get()
    val part = intent.getStringExtra(EXTRA_PART).orEmpty()
    val reply =
        koin
            .get<WirdCenter>()
            .answer(answer, intent.getIntExtra(EXTRA_DAY, 0), intent.getStringExtra(EXTRA_UNDO), part)
    koin.get<AndroidWirdWidgets>().drawn()
    val manager = getSystemService(NotificationManager::class.java)
    if (reply == null) manager.cancel(wirdTag(part), 0) else showWird(reply.notice(part))
}

private suspend fun Context.showWird(notice: WirdNotice) {
    val manager = getSystemService(NotificationManager::class.java)
    if (!mayNotify()) return
    // Default and not low: the reply stays among the reminders, where the one it answers was, only without a sound.
    val channel =
        NotificationChannel(ANSWERED, getString(R.string.channel_wird_answered), NotificationManager.IMPORTANCE_DEFAULT)
            .apply {
                setSound(null, null)
                enableVibration(false)
            }
    manager.createNotificationChannel(channel)
    val builder =
        Notification
            .Builder(this, ANSWERED)
            .setSmallIcon(UiR.drawable.ic_notification)
            .setContentTitle(notice.title)
            .setContentText(notice.body)
            .setStyle(Notification.BigTextStyle().bigText(notice.body))
            .setContentIntent(linkIntent(AppShortcut.WIRD.id))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setGroup(wirdTag(notice.part))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(wirdTimeout(notice.day, System.currentTimeMillis()))
    addAnswers(builder, notice)
    manager.notify(wirdTag(notice.part), 0, builder.build())
}
