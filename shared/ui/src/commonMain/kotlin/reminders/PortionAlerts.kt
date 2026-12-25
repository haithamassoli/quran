package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.alert_portion
import com.haithamassoli.aywabayan.ui.resources.alert_portion_body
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
    /** The two portions of the day; one notification when they come at the same time. */
    fun forDay(day: ReminderDay): List<ReminderEvent> {
        val hifz = portion(day)
        val wird = wird(day)
        if (hifz == null || wird == null || hifz.atMillis != wird.atMillis) return listOfNotNull(hifz, wird)
        return listOf(wird.copy(body = "${wird.body}\n${hifz.body}"))
    }

    private fun wird(day: ReminderDay): ReminderEvent? {
        val date = dateOf(day).toEpochDays()
        val alert = settings.wirdDays.find { settings.wird && it.day.toLong() == date } ?: return null
        return ReminderEvent(
            timeOf(day, settings.wirdPrayer, settings.wirdMinute),
            text.string(Res.string.wird_alert_title),
            alert.body,
            unspoken(),
            ReminderKind.WIRD,
            wirdDay = alert.day,
            answers = listOfNotNull(WirdAnswer.READ.takeIf { alert.mushaf }, WirdAnswer.PAUSE),
        )
    }

    private fun dateOf(day: ReminderDay) = Instant.fromEpochMilliseconds(day.startMillis).toLocalDateTime(zone).date

    private fun timeOf(
        day: ReminderDay,
        prayer: Int?,
        minute: Int,
    ): Long =
        if (prayer == null) {
            dateOf(day)
                .atTime(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR)
                .toInstant(zone)
                .toEpochMilliseconds()
        } else {
            day.prayers[prayer].atMillis + AFTER_PRAYER_DELAY * MINUTE
        }

    /** No recording speaks of the portions. */
    private fun unspoken() = if (settings.reminderSound == "spoken") "default" else settings.reminderSound

    /** Silent on the days off, and once the portion is done: a reminder of it then would only nag. */
    private fun portion(day: ReminderDay): ReminderEvent? {
        val date = dateOf(day)
        val due =
            settings.portion && date.dayOfWeek.isoDayNumber % DayOfWeek.entries.size in settings.portionDays &&
                date.toEpochDays() != settings.portionDoneDay?.toLong() &&
                date.toEpochDays() >= (settings.quietUntil ?: 0)
        if (!due) return null
        return ReminderEvent(
            timeOf(day, settings.portionPrayer, settings.portionMinute),
            text.string(Res.string.alert_portion),
            text.string(Res.string.alert_portion_body),
            unspoken(),
            ReminderKind.PORTION,
        )
    }
}

private const val MINUTE = 60_000L
