package com.haithamassoli.aywabayan.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import com.haithamassoli.aywabayan.core.reminders.ReminderKind
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import java.util.concurrent.TimeUnit
import com.haithamassoli.aywabayan.ui.R as UiR

// Explicit references retain the clips when release builds shrink resources.
private class Clip(
    val audio: Int,
    val label: Int,
    val take: Int = 1,
)

private val clips =
    mapOf(
        "adhan_mishary" to Clip(R.raw.adhan_mishary, R.string.channel_mishary),
        "adhan_qatami" to Clip(R.raw.adhan_qatami, R.string.channel_qatami),
        "adhan_suraihi" to Clip(R.raw.adhan_suraihi, R.string.channel_suraihi),
        "dhikr_morning" to Clip(R.raw.dhikr_morning, R.string.channel_morning),
        "dhikr_evening" to Clip(R.raw.dhikr_evening, R.string.channel_evening),
        "dhikr_after" to Clip(R.raw.dhikr_after, R.string.channel_after),
        "dhikr_sleep" to Clip(R.raw.dhikr_sleep, R.string.channel_sleep),
        "dhikr_friday" to Clip(R.raw.dhikr_friday, R.string.channel_friday),
        "dhikr_salawat" to Clip(R.raw.dhikr_salawat, R.string.channel_salawat),
        "dhikr_salawat_2" to Clip(R.raw.dhikr_salawat_2, R.string.channel_salawat, 2),
        "dhikr_salawat_3" to Clip(R.raw.dhikr_salawat_3, R.string.channel_salawat, 3),
        "dhikr_salawat_4" to Clip(R.raw.dhikr_salawat_4, R.string.channel_salawat, 4),
        "dhikr_salawat_5" to Clip(R.raw.dhikr_salawat_5, R.string.channel_salawat, 5),
        "dhikr_salawat_6" to Clip(R.raw.dhikr_salawat_6, R.string.channel_salawat, 6),
        "dhikr_salawat_7" to Clip(R.raw.dhikr_salawat_7, R.string.channel_salawat, 7),
        "dhikr_salawat_8" to Clip(R.raw.dhikr_salawat_8, R.string.channel_salawat, 8),
        "dhikr_tasbih" to Clip(R.raw.dhikr_tasbih, R.string.channel_tasbih),
        "dhikr_tasbih_2" to Clip(R.raw.dhikr_tasbih_2, R.string.channel_tasbih, 2),
        "dhikr_tasbih_3" to Clip(R.raw.dhikr_tasbih_3, R.string.channel_tasbih, 3),
        "dhikr_istighfar" to Clip(R.raw.dhikr_istighfar, R.string.channel_istighfar),
        "dhikr_istighfar_2" to Clip(R.raw.dhikr_istighfar_2, R.string.channel_istighfar, 2),
        "dhikr_iqama" to Clip(R.raw.dhikr_iqama, R.string.channel_iqama),
        "dhikr_before" to Clip(R.raw.dhikr_before, R.string.channel_before),
        "prayer_fajr" to Clip(R.raw.prayer_fajr, R.string.channel_fajr),
        "prayer_dhuhr" to Clip(R.raw.prayer_dhuhr, R.string.channel_dhuhr),
        "prayer_asr" to Clip(R.raw.prayer_asr, R.string.channel_asr),
        "prayer_maghrib" to Clip(R.raw.prayer_maghrib, R.string.channel_maghrib),
        "prayer_isha" to Clip(R.raw.prayer_isha, R.string.channel_isha),
        "tone_01" to Clip(R.raw.tone_01, R.string.channel_tone),
        "tone_02" to Clip(R.raw.tone_02, R.string.channel_tone),
        "tone_03" to Clip(R.raw.tone_03, R.string.channel_tone),
        "tone_04" to Clip(R.raw.tone_04, R.string.channel_tone),
        "tone_05" to Clip(R.raw.tone_05, R.string.channel_tone),
        "tone_06" to Clip(R.raw.tone_06, R.string.channel_tone),
        "tone_07" to Clip(R.raw.tone_07, R.string.channel_tone),
    )

internal suspend fun Context.previewNotification(
    sound: String,
    kind: ReminderKind,
    overSilent: Boolean,
) {
    val title = getString(R.string.notification_preview)
    showReminder(ReminderEvent(System.currentTimeMillis(), title, label(sound), sound, kind, overSilent))
}

/** The ringer mutes notifications but not alarms. A reminder the reader wants without sound stays a notification. */
private val ReminderEvent.playsAsAlarm: Boolean get() = overSilent && sound != "silent"

/**
 * A reminder for a silenced phone goes to a channel without sound, and [AlarmSound] plays its clip. Android never
 * changes the sound of a channel that exists, so these channels need ids of their own.
 */
internal val ReminderEvent.channelId: String get() = (if (playsAsAlarm) SILENCED else "reminder_") + sound

private const val SILENCED = "silenced_"

/** Earlier versions named the alarm sound in the channel, which Samsung's One UI mutes in silent and vibrate mode. */
private const val LEGACY_ALARM = "alarm_"

/** The daily dua and the Wasilah had reminders of their own until their recordings were removed. */
private val removedChannels = listOf("dhikr_dua", "dhikr_wasilah").flatMap { listOf("reminder_$it", SILENCED + it) }
private var legacyRemoved = false

internal suspend fun Context.showReminder(event: ReminderEvent) {
    val manager = getSystemService(NotificationManager::class.java)
    if (!mayNotify()) return
    removeLegacyChannels(manager)
    val channel = channel(event)
    manager.createNotificationChannel(channel)
    // The wird's has a place of its own, whatever it says, which its answers take over (WirdNotifications.kt).
    val wird = event.kind == ReminderKind.WIRD
    val tag = if (wird) wirdTag(event.wirdPart) else event.title
    val builder =
        Notification
            .Builder(this, channel.id)
            .setSmallIcon(UiR.drawable.ic_notification)
            .setContentTitle(event.title)
            .setContentText(event.body)
            .setStyle(Notification.BigTextStyle().bigText(event.body))
            .setWhen(event.atMillis)
            .setContentIntent(event.link?.let(::linkIntent) ?: remindersLink())
            .setCategory(if (event.playsAsAlarm) Notification.CATEGORY_ALARM else Notification.CATEGORY_REMINDER)
            // Android 16 bundles notifications without a group and mutes all but the first: the adhan would silence the
            // iqama reminder that follows within minutes. A group of its own lets each reminder sound.
            .setGroup(tag)
            .setAutoCancel(true)
            // The sound service posts it again when the clip ends. That must not alert a second time.
            .setOnlyAlertOnce(event.playsAsAlarm)
            .setTimeoutAfter(
                if (wird) wirdTimeout(event.wirdDay, System.currentTimeMillis()) else TimeUnit.MINUTES.toMillis(15),
            )
    if (wird) addAnswers(builder, event.wirdNotice())
    val notification = builder.build()
    // The reader can lower or block the channel in system settings. Play only where the channel may still make a sound.
    val importance = manager.getNotificationChannel(channel.id)?.importance ?: NotificationManager.IMPORTANCE_NONE
    if (!event.playsAsAlarm || importance < NotificationManager.IMPORTANCE_DEFAULT) {
        manager.notify(tag, 0, notification)
        return
    }
    val sound = soundUri(event.sound) ?: Settings.System.DEFAULT_NOTIFICATION_URI
    if (!showWithSound(event.title.hashCode(), notification, sound)) {
        // Without the service Android 17 mutes the clip in the background. Earlier versions still play it.
        manager.notify(tag, 0, notification)
        AlarmSound.play(this, sound)
    }
}

/** Android 13 and later show nothing until the reader allowed it. */
internal fun Context.mayNotify(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/** System settings would keep listing them, unused. Runs once a process, on the reminder queue. */
private fun removeLegacyChannels(manager: NotificationManager) {
    if (legacyRemoved) return
    legacyRemoved = true
    manager.notificationChannels
        .filter { it.id.startsWith(LEGACY_ALARM) || it.id in removedChannels }
        .forEach { manager.deleteNotificationChannel(it.id) }
}

// Keep a stable named URI across resource renumbering and app upgrades.
private fun Context.soundUri(sound: String): Uri? =
    clips[sound]?.let { "android.resource://$packageName/raw/${resources.getResourceEntryName(it.audio)}".toUri() }

/** The channel owns its immutable sound and audio usage, so a reminder for a silenced phone has a second channel. */
private fun Context.channel(event: ReminderEvent): NotificationChannel {
    val sound = event.sound
    val alarm = event.playsAsAlarm
    val name = if (alarm) getString(R.string.channel_alarm, label(sound)) else label(sound)
    val channel = NotificationChannel(event.channelId, name, NotificationManager.IMPORTANCE_HIGH)
    val uri = soundUri(sound)
    when {
        // The app plays the clip of a silenced phone's reminder itself. A sound here would play it twice.
        sound == "silent" || alarm -> {
            channel.setSound(null, null)
        }

        uri != null -> {
            channel.setSound(uri, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
        }
    }
    return channel
}

private fun Context.label(sound: String): String {
    val clip = clips[sound]
    val tone = sound.substringAfter('_').toIntOrNull()?.displayNumber()
    return when {
        sound == "silent" -> getString(R.string.channel_silent)

        clip == null -> getString(R.string.channel_default)

        // Each take has a channel of its own, so the reader can tell them apart in the system settings.
        clip.take > 1 -> getString(R.string.channel_take, getString(clip.label), clip.take.displayNumber())

        tone == null -> getString(clip.label)

        else -> getString(clip.label, tone)
    }
}
