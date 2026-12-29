package com.haithamassoli.aywabayan.core.reminders

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

val dailyClips = listOf("tasbih", "istighfar", "salawat")

/** The frequent adhkar were recorded in several takes. Rotating them keeps 32 alerts a day from sounding alike. */
private val clipTakes = mapOf("salawat" to 8, "tasbih" to 3, "istighfar" to 2)

/** The first take keeps the clip's plain name, so channels created before the other takes keep working. */
fun spokenClip(
    clip: String,
    occurrence: Long = 0,
): String {
    val take = occurrence.mod(clipTakes[clip] ?: 1)
    return if (take == 0) "dhikr_$clip" else "dhikr_${clip}_${take + 1}"
}

/** The reminder sound that says what each reminder is about instead of one tone for all. */
const val SPOKEN = "spoken"

/** The prayer sound that names each prayer instead of an adhan. */
const val BY_PRAYER = "by_prayer"
private val prayerClips = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

fun adhanSound(
    sound: String,
    prayer: Int,
) = if (sound == BY_PRAYER) "prayer_${prayerClips[prayer]}" else sound

internal const val AFTER_PRAYER_DELAY = 30
private const val ADHKAR_DELAY = 15
private const val BEDTIME = 22
private const val FRIDAY_HOUR = 10
internal const val MINUTES_PER_HOUR = 60
internal const val MINUTE_MILLIS = 60_000L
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
    ) = if (settings.reminderSound == SPOKEN) spokenClip(clip, occurrence) else settings.reminderSound

    private fun dhikr(
        at: Long,
        title: String,
        body: String,
        clip: String,
        occurrence: Long = 0,
    ) = ReminderEvent(
        at,
        title,
        body,
        sound(clip, occurrence),
        ReminderKind.DHIKR,
        settings.dhikrOverSilent,
    )

    private fun alert(
        at: Long,
        words: ReminderWords,
        clip: String,
    ) = dhikr(at, words.title, words.body, clip)

    fun forDay(day: ReminderDay): List<ReminderEvent> =
        buildList {
            day.prayers.forEachIndexed { index, prayer ->
                if (index in settings.prayers) addAll(prayerAlerts(index, prayer))
                if (settings.afterPrayer) {
                    add(
                        alert(
                            prayer.atMillis + AFTER_PRAYER_DELAY * MINUTE_MILLIS,
                            text.afterPrayer,
                            "after",
                        ),
                    )
                }
            }
            if (settings.morning) {
                add(
                    alert(
                        day.prayers.first().atMillis + ADHKAR_DELAY * MINUTE_MILLIS,
                        text.morning,
                        "morning",
                    ),
                )
            }
            if (settings.evening) {
                add(
                    alert(
                        day.prayers[2].atMillis + ADHKAR_DELAY * MINUTE_MILLIS,
                        text.evening,
                        "evening",
                    ),
                )
            }
            addAll(PortionAlerts(settings, zone, text).forDay(day))
            addAll(fixedAlerts(day))
        }

    private fun prayerAlerts(
        index: Int,
        prayer: PrayerTime,
    ): List<ReminderEvent> =
        buildList {
            fun label(template: String) = template.replace("%1\$s", prayer.name)
            val at = prayer.atMillis
            val title = label(text.prayer)

            // These reminders use the sound picked for adhkar but belong to the prayer, so its switch decides.
            fun around(
                minutes: Int,
                title: String,
                body: String,
                clip: String,
            ) = ReminderEvent(
                at + minutes * MINUTE_MILLIS,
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
                    label(text.now),
                    adhanSound(settings.prayerSound, index),
                    ReminderKind.ADHAN,
                    settings.prayerOverSilent,
                ),
            )
            if (settings.beforeMinutes > 0) {
                add(around(-settings.beforeMinutes, title, label(text.before), "before"))
            }
            val iqama = settings.iqama[index]
            if (settings.iqamaAlert && iqama > 0) {
                add(around(iqama, title, label(text.iqama), "iqama"))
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
            if (settings.night) add(alert(at(BEDTIME), text.night, "sleep"))
            if (settings.friday && date.dayOfWeek == DayOfWeek.FRIDAY) {
                add(alert(at(FRIDAY_HOUR), text.friday, "friday"))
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
                add(dhikr(instant, text.dhikrTitle, body, dailyClips[index], occurrence))
            }
        }
}
