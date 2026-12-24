package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.alert_adhkar
import com.haithamassoli.aywabayan.ui.resources.alert_after
import com.haithamassoli.aywabayan.ui.resources.alert_before
import com.haithamassoli.aywabayan.ui.resources.alert_duas
import com.haithamassoli.aywabayan.ui.resources.alert_evening
import com.haithamassoli.aywabayan.ui.resources.alert_friday
import com.haithamassoli.aywabayan.ui.resources.alert_iqama
import com.haithamassoli.aywabayan.ui.resources.alert_morning
import com.haithamassoli.aywabayan.ui.resources.alert_now
import com.haithamassoli.aywabayan.ui.resources.alert_portion
import com.haithamassoli.aywabayan.ui.resources.alert_portion_body
import com.haithamassoli.aywabayan.ui.resources.alert_prayer
import com.haithamassoli.aywabayan.ui.resources.alert_prayers
import com.haithamassoli.aywabayan.ui.resources.alert_sleep
import com.haithamassoli.aywabayan.ui.resources.alert_wasilah
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
import com.haithamassoli.aywabayan.ui.resources.prayer_jumuah
import com.haithamassoli.aywabayan.ui.resources.reminders_after_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_widget
import com.haithamassoli.aywabayan.ui.resources.reminders_dua
import com.haithamassoli.aywabayan.ui.resources.reminders_evening
import com.haithamassoli.aywabayan.ui.resources.reminders_friday
import com.haithamassoli.aywabayan.ui.resources.reminders_morning
import com.haithamassoli.aywabayan.ui.resources.reminders_my_location
import com.haithamassoli.aywabayan.ui.resources.reminders_night
import com.haithamassoli.aywabayan.ui.resources.reminders_wasilah
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import kotlin.time.Instant

internal data class ReminderText(
    val prayers: List<String>,
    val adhkar: List<String>,
    val duas: List<String>,
    val string: (StringResource) -> String,
)

// Native receivers need Arabic content even without a Compose window. Read the bundled resources
// once on first use, outside the loop that fills the notification queue and WidgetKit timeline.
internal val reminderText by lazy {
    runBlocking {
        val labels =
            listOf(
                Res.string.bookmark_time_am,
                Res.string.bookmark_time_pm,
                Res.string.alert_prayer,
                Res.string.alert_now,
                Res.string.alert_before,
                Res.string.alert_iqama,
                Res.string.alert_wasilah,
                Res.string.alert_morning,
                Res.string.alert_evening,
                Res.string.alert_after,
                Res.string.alert_sleep,
                Res.string.alert_friday,
                Res.string.reminders_wasilah,
                Res.string.reminders_morning,
                Res.string.reminders_evening,
                Res.string.reminders_after_prayer,
                Res.string.reminders_dua,
                Res.string.reminders_night,
                Res.string.reminders_friday,
                Res.string.reminders_dhikr_widget,
                Res.string.reminders_my_location,
                Res.string.prayer_jumuah,
                Res.string.alert_portion,
                Res.string.alert_portion_body,
            )
        val strings = labels.associateWith { getString(it) }
        ReminderText(
            getStringArray(Res.array.alert_prayers),
            getStringArray(Res.array.alert_adhkar),
            getStringArray(Res.array.alert_duas),
            strings::getValue,
        )
    }
}

internal val dailyClips = listOf("tasbih", "istighfar", "salawat")

/** The frequent adhkar were recorded in several takes. Rotating them keeps 32 alerts a day from sounding alike. */
private val clipTakes = mapOf("salawat" to 8, "tasbih" to 3, "istighfar" to 2)

/** The first take keeps the clip's plain name, so channels created before the other takes keep working. */
internal fun spokenClip(
    clip: String,
    occurrence: Long = 0,
): String {
    val take = occurrence.mod(clipTakes[clip] ?: 1)
    return if (take == 0) "dhikr_$clip" else "dhikr_${clip}_${take + 1}"
}

/** The prayer sound that names each prayer instead of an adhan. */
internal const val BY_PRAYER = "by_prayer"
private val prayerClips = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

internal fun adhanSound(
    sound: String,
    prayer: Int,
) = if (sound == BY_PRAYER) "prayer_${prayerClips[prayer]}" else sound

private const val AFTER_PRAYER_DELAY = 30
private const val ADHKAR_DELAY = 15
private const val WASILAH_DELAY = 5
private const val NOON = 12
private const val BEDTIME = 22
private const val FRIDAY_HOUR = 10
private const val MINUTES_PER_HOUR = 60
private const val MINUTE = 60_000L
private const val MORNING_START = 8 * 60
private const val ACTIVE_MINUTES = 14 * 60

/** Keep the spoken clips paired with the corresponding notification, even if alert types coincide. */
internal class DailyAlerts(
    private val settings: ReminderSettings,
    private val zone: TimeZone,
    private val text: ReminderText,
) {
    private fun sound(
        clip: String,
        occurrence: Long = 0,
    ) = if (settings.reminderSound == "spoken") spokenClip(clip, occurrence) else settings.reminderSound

    private fun dhikr(
        at: Long,
        title: StringResource,
        body: String,
        clip: String,
        occurrence: Long = 0,
    ) = ReminderEvent(
        at,
        text.string(title),
        body,
        sound(clip, occurrence),
        ReminderKind.DHIKR,
        settings.dhikrOverSilent,
    )

    private fun alert(
        at: Long,
        title: StringResource,
        body: StringResource,
        clip: String,
    ) = dhikr(at, title, text.string(body), clip)

    fun forDay(day: ReminderDay): List<ReminderEvent> =
        buildList {
            day.prayers.forEachIndexed { index, prayer ->
                if (index in settings.prayers) addAll(prayerAlerts(index, prayer))
                if (settings.afterPrayer) {
                    add(
                        alert(
                            prayer.atMillis + AFTER_PRAYER_DELAY * MINUTE,
                            Res.string.reminders_after_prayer,
                            Res.string.alert_after,
                            "after",
                        ),
                    )
                }
            }
            if (settings.morning) {
                add(
                    alert(
                        day.prayers.first().atMillis + ADHKAR_DELAY * MINUTE,
                        Res.string.reminders_morning,
                        Res.string.alert_morning,
                        "morning",
                    ),
                )
            }
            if (settings.evening) {
                add(
                    alert(
                        day.prayers[2].atMillis + ADHKAR_DELAY * MINUTE,
                        Res.string.reminders_evening,
                        Res.string.alert_evening,
                        "evening",
                    ),
                )
            }
            portion(day)?.let(::add)
            addAll(fixedAlerts(day))
        }

    /** Silent on the days off, and once the portion is done: a reminder of it then would only nag. */
    private fun portion(day: ReminderDay): ReminderEvent? {
        val date = Instant.fromEpochMilliseconds(day.startMillis).toLocalDateTime(zone).date
        val due =
            settings.portion && date.dayOfWeek.isoDayNumber % DayOfWeek.entries.size in settings.portionDays &&
                date.toEpochDays() != settings.portionDoneDay?.toLong()
        if (!due) return null
        val prayer = settings.portionPrayer
        val minute = settings.portionMinute
        val at =
            if (prayer == null) {
                date.atTime(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR).toInstant(zone).toEpochMilliseconds()
            } else {
                day.prayers[prayer].atMillis + AFTER_PRAYER_DELAY * MINUTE
            }
        return ReminderEvent(
            at,
            text.string(Res.string.alert_portion),
            text.string(Res.string.alert_portion_body),
            // No recording speaks of the portion.
            if (settings.reminderSound == "spoken") "default" else settings.reminderSound,
            ReminderKind.PORTION,
        )
    }

    private fun prayerAlerts(
        index: Int,
        prayer: PrayerTime,
    ): List<ReminderEvent> =
        buildList {
            fun label(resource: StringResource) = text.string(resource).replace("%1\$s", prayer.name)
            val at = prayer.atMillis
            val title = label(Res.string.alert_prayer)

            // These reminders use the sound picked for adhkar but belong to the prayer, so its switch decides.
            fun around(
                minutes: Int,
                title: String,
                body: String,
                clip: String,
            ) = ReminderEvent(
                at + minutes * MINUTE,
                title,
                body,
                sound(clip),
                ReminderKind.AROUND_PRAYER,
                settings.prayerOverSilent,
            )
            add(
                ReminderEvent(
                    at,
                    title,
                    label(Res.string.alert_now),
                    adhanSound(settings.prayerSound, index),
                    ReminderKind.ADHAN,
                    settings.prayerOverSilent,
                ),
            )
            if (settings.beforeMinutes > 0) {
                add(around(-settings.beforeMinutes, title, label(Res.string.alert_before), "before"))
            }
            if (settings.wasilah) {
                val wasilah = text.string(Res.string.reminders_wasilah)
                add(around(WASILAH_DELAY, wasilah, text.string(Res.string.alert_wasilah), "wasilah"))
            }
            val iqama = settings.iqama[index]
            if (settings.iqamaAlert && iqama > 0) {
                add(around(iqama, title, label(Res.string.alert_iqama), "iqama"))
            }
        }

    private fun fixedAlerts(day: ReminderDay): List<ReminderEvent> =
        buildList {
            val start = Instant.fromEpochMilliseconds(day.startMillis)
            val date = start.toLocalDateTime(zone).date

            fun at(
                hour: Int,
                minute: Int = 0,
            ) = date.atTime(hour, minute).toInstant(zone).toEpochMilliseconds()
            if (settings.dua) {
                add(dhikr(at(NOON), Res.string.reminders_dua, day.dua, "dua"))
            }
            if (settings.night) add(alert(at(BEDTIME), Res.string.reminders_night, Res.string.alert_sleep, "sleep"))
            if (settings.friday && date.dayOfWeek == DayOfWeek.FRIDAY) {
                add(alert(at(FRIDAY_HOUR), Res.string.reminders_friday, Res.string.alert_friday, "friday"))
            }
            val clips = dailyClips.indices.filter { dailyClips[it] in settings.dailyKinds }
            repeat(settings.dailyCount) { i ->
                val minute = MORNING_START + ACTIVE_MINUTES * (2 * i + 1) / (2 * settings.dailyCount)
                val slot = date.toEpochDays() + i
                val index = clips[slot.mod(clips.size)]
                // Count this kind's turns rather than slots, so each kind steps through all of its takes.
                val occurrence = slot.floorDiv(clips.size)
                val instant = at(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR)
                val body = text.adhkar[index]
                add(dhikr(instant, Res.string.reminders_dhikr_widget, body, dailyClips[index], occurrence))
            }
        }
}
