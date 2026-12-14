package com.haithamassoli.aywabayan.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import androidx.core.net.toUri
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.reminders.ReminderEvent
import java.util.concurrent.TimeUnit

// Explicit references retain the clips when release builds shrink resources.
private class Clip(
    val audio: Int,
    val label: Int,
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
        "dhikr_salawat" to Clip(R.raw.dhikr_salawat, R.string.channel_salawat),
        "dhikr_tasbih" to Clip(R.raw.dhikr_tasbih, R.string.channel_tasbih),
        "dhikr_istighfar" to Clip(R.raw.dhikr_istighfar, R.string.channel_istighfar),
        "dhikr_dua" to Clip(R.raw.dhikr_dua, R.string.channel_dua),
        "dhikr_wasilah" to Clip(R.raw.dhikr_wasilah, R.string.channel_wasilah),
        "dhikr_iqama" to Clip(R.raw.dhikr_iqama, R.string.channel_iqama),
        "dhikr_before" to Clip(R.raw.dhikr_before, R.string.channel_before),
        "tone_01" to Clip(R.raw.tone_01, R.string.channel_tone),
        "tone_02" to Clip(R.raw.tone_02, R.string.channel_tone),
        "tone_03" to Clip(R.raw.tone_03, R.string.channel_tone),
        "tone_04" to Clip(R.raw.tone_04, R.string.channel_tone),
        "tone_05" to Clip(R.raw.tone_05, R.string.channel_tone),
        "tone_06" to Clip(R.raw.tone_06, R.string.channel_tone),
        "tone_07" to Clip(R.raw.tone_07, R.string.channel_tone),
    )

internal fun Context.previewNotification(sound: String) {
    showReminder(
        ReminderEvent(System.currentTimeMillis(), getString(R.string.notification_preview), label(sound), sound),
    )
}

internal fun Context.showReminder(event: ReminderEvent) {
    val manager = getSystemService(NotificationManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        return
    }
    val channel = channel(event.sound)
    manager.createNotificationChannel(channel)
    val notification =
        Notification
            .Builder(this, channel.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(event.title)
            .setContentText(event.body)
            .setStyle(Notification.BigTextStyle().bigText(event.body))
            .setWhen(event.atMillis)
            .setContentIntent(remindersLink())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setTimeoutAfter(TimeUnit.MINUTES.toMillis(15))
            .build()
    manager.notify(event.title, 0, notification)
}

/** The channel owns its immutable sound. Keep a stable named URI across resource renumbering and app upgrades. */
private fun Context.channel(sound: String): NotificationChannel {
    val channel = NotificationChannel("reminder_$sound", label(sound), NotificationManager.IMPORTANCE_HIGH)
    if (sound == "silent") channel.setSound(null, null)
    clips[sound]?.let { clip ->
        val uri = "android.resource://$packageName/raw/${resources.getResourceEntryName(clip.audio)}".toUri()
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
        channel.setSound(uri, attributes)
    }
    return channel
}

private fun Context.label(sound: String): String {
    val clip = clips[sound]
    val tone = sound.substringAfter('_').toIntOrNull()?.toArabicIndicDigits()
    return when {
        sound == "silent" -> getString(R.string.channel_silent)
        clip == null -> getString(R.string.channel_default)
        tone == null -> getString(clip.label)
        else -> getString(clip.label, tone)
    }
}
