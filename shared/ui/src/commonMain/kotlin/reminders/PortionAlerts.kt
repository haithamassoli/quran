package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.alert_portion
import com.haithamassoli.aywabayan.ui.resources.alert_portion_body
import com.haithamassoli.aywabayan.ui.resources.wird_alert_and
import com.haithamassoli.aywabayan.ui.resources.wird_alert_title
import com.haithamassoli.aywabayan.ui.wird.WirdAnswer
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** The reminders of what the reader set for themselves: the portion of «حفظي» and that of «وردي». */
internal class PortionAlerts(
    private val settings: ReminderSettings,
    private val zone: TimeZone,
    private val text: ReminderText,
) {
    /** Each has a notification of its own, at the same time too: answering or finishing one leaves the other there. */
    fun forDay(day: ReminderDay): List<ReminderEvent> = listOfNotNull(portion(day)) + wirds(day)

    /** One notification for the wirds that share a time, however they came to share it. */
    private fun wirds(day: ReminderDay): List<ReminderEvent> {
        if (!settings.wird) return emptyList()
        val date = dateOf(day).toEpochDays()
        return settings.wirdDays
            .filter { it.day.toLong() == date }
            .groupBy { alert ->
                timeOf(day, alert.part.toIntOrNull()?.let(settings::surahTime) ?: settings.wirdTime)
            }.map { (at, alerts) ->
                ReminderEvent(
                    at,
                    text.string(Res.string.wird_alert_title),
                    alerts.map { it.body }.reduce(::both),
                    unspoken(),
                    ReminderKind.WIRD,
                    wirdDay = alerts.first().day,
                    wirdPart = joinedParts(alerts.map { it.part }),
                    answers = listOfNotNull(WirdAnswer.READ.takeIf { alerts.any { it.mushaf } }, WirdAnswer.PAUSE),
                )
            }
    }

    private fun both(
        one: String,
        other: String,
    ) = text
        .string(Res.string.wird_alert_and)
        .replace("%2\$s", other)
        // What an open wird says is a sentence.
        .replace("%1\$s", one.removeSuffix("."))

    private fun dateOf(day: ReminderDay) = Instant.fromEpochMilliseconds(day.startMillis).toLocalDateTime(zone).date

    private fun timeOf(
        day: ReminderDay,
        time: ReminderTime,
    ): Long =
        if (time.prayer == null) {
            dateOf(day)
                .atTime(time.minute / MINUTES_PER_HOUR, time.minute % MINUTES_PER_HOUR)
                .toInstant(zone)
                .toEpochMilliseconds()
        } else {
            day.prayers[time.prayer].atMillis + AFTER_PRAYER_DELAY * MINUTE_MILLIS
        }

    /** No recording speaks of the portions. */
    private fun unspoken() = if (settings.reminderSound == SPOKEN) "default" else settings.reminderSound

    /** Silent on the days off, and once the portion is done: a reminder of it then would only nag. */
    private fun portion(day: ReminderDay): ReminderEvent? {
        val date = dateOf(day)
        val due =
            settings.portion && date.dayOfWeek.isoDayNumber % DayOfWeek.entries.size in settings.portionDays &&
                date.toEpochDays() != settings.portionDoneDay?.toLong() &&
                date.toEpochDays() >= (settings.quietUntil ?: 0)
        if (!due) return null
        return ReminderEvent(
            timeOf(day, ReminderTime(settings.portionPrayer, settings.portionMinute)),
            text.string(Res.string.alert_portion),
            text.string(Res.string.alert_portion_body),
            unspoken(),
            ReminderKind.PORTION,
        )
    }
}
