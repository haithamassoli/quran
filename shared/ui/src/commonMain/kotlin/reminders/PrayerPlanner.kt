package com.haithamassoli.aywabayan.ui.reminders

import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerAdjustments
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
import com.haithamassoli.aywabayan.ui.resources.prayer_jumuah
import com.haithamassoli.aywabayan.ui.resources.reminders_my_location
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.sign
import kotlin.time.Instant

/** Match the Android and iOS calendar by stepping in local dates, never 24-hour intervals. */
internal class PrayerPlanner(
    private val settings: ReminderSettings,
    private val text: ReminderText = reminderText,
) {
    private val western = ReminderDigits.western
    private val am = text.string(Res.string.bookmark_time_am)
    private val pm = text.string(Res.string.bookmark_time_pm)
    private val place = settings.place()
    private val cityName = place.name ?: text.string(Res.string.reminders_my_location)
    private val zone = TimeZone.of(place.zone)
    private val method = settings.method(place)
    private val adjustments = settings.adjustments
    private val parameters =
        method.parameters.copy(
            madhab = if (settings.hanafi) Madhab.HANAFI else Madhab.SHAFI,
            prayerAdjustments =
                PrayerAdjustments(
                    fajr = adjustments[0],
                    dhuhr = adjustments[1],
                    asr = adjustments[2],
                    maghrib = adjustments[3],
                    isha = adjustments[4],
                ),
        )

    // adhan2 places Maghrib at sunset. The Shia methods wait for a depression angle, which is the Isha of that angle.
    private val maghribParameters =
        method.maghribAngle?.let { angle ->
            parameters.copy(
                ishaAngle = angle,
                ishaInterval = 0,
                methodAdjustments = PrayerAdjustments(),
                prayerAdjustments = PrayerAdjustments(isha = adjustments[3]),
            )
        }

    /** [count] local days from [first] days after today: -1 starts with yesterday. */
    fun days(
        nowMillis: Long,
        count: Int,
        first: Int = 0,
    ): List<ReminderDay> {
        val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
        return List(count) { offset -> day(today.plus(first + offset, DateTimeUnit.DAY)) }
    }

    fun upcoming(
        nowMillis: Long,
        count: Int,
    ): LivePrayers {
        val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
        // Isha of the previous civil day can still be ahead at high latitudes.
        val prayers =
            generateSequence(today.plus(-1, DateTimeUnit.DAY)) { it.plus(1, DateTimeUnit.DAY) }
                // Corrections can swap two close times, Maghrib and an early Isha; the lock screen counts in time order.
                .flatMap { day(it).prayers.sortedBy { prayer -> prayer.atMillis } }
                .filter { it.atMillis > nowMillis }
                .take(count)
        return LivePrayers(cityName, prayers.toList())
    }

    private fun day(date: LocalDate): ReminderDay {
        val parts = DateComponents(date.year, date.month.number, date.day)
        val times = solar(parts, parameters)
        val maghrib = maghribParameters?.let { solar(parts, it).isha } ?: times.maghrib
        val prayers = listOf(times.fajr, times.dhuhr, times.asr, maghrib, times.isha)
        val index = date.toEpochDays()
        val friday = settings.jumuah && date.dayOfWeek == DayOfWeek.FRIDAY
        return ReminderDay(
            date.atStartOfDayIn(zone).toEpochMilliseconds(),
            cityName,
            prayers.mapIndexed { i, instant ->
                val at = instant.toEpochMilliseconds()
                val iqama = at + settings.iqama[i] * MINUTE_MILLIS
                val name = if (friday && i == DHUHR) text.string(Res.string.prayer_jumuah) else text.prayers[i]
                PrayerTime(at, name, label(at), iqama, label(iqama))
            },
            text.adhkar[index.mod(text.adhkar.size)],
            text.duas[index.mod(text.duas.size)],
            settings.liveWidget,
            place.zone,
        )
    }

    /**
     * adhan2 throws for a day the sun does not rise or set, beyond the polar circles. Such a day takes the times of
     * the nearest latitude where it still does, on the same meridian, so the place keeps a timetable all year.
     */
    private fun solar(
        parts: DateComponents,
        parameters: CalculationParameters,
    ): PrayerTimes =
        try {
            PrayerTimes(place.coordinates, parts, parameters)
        } catch (_: IllegalStateException) {
            val latitude = POLAR_LATITUDE * sign(place.coordinates.latitude)
            PrayerTimes(Coordinates(latitude, place.coordinates.longitude), parts, parameters)
        }

    private fun label(millis: Long) =
        Instant
            .fromEpochMilliseconds(millis)
            .toLocalDateTime(zone)
            .time
            .clockLabel(am, pm, western = western)

    fun events(
        nowMillis: Long,
        count: Int,
        limit: Int = Int.MAX_VALUE,
    ): List<ReminderEvent> {
        if (!settings.enabled) return emptyList()
        val alerts = DailyAlerts(settings, zone, text)
        // An Isha follow-up may belong to the previous civil day at high latitudes.
        val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
        val horizon = today.plus(count, DateTimeUnit.DAY).atStartOfDayIn(zone).toEpochMilliseconds()
        // Complete each local day before stopping. A dense schedule can fill the iOS queue
        // in a day or two, whereas a Friday-only schedule needs the full horizon.
        val result = mutableListOf<ReminderEvent>()
        for (offset in -1 until count) {
            val date = today.plus(offset, DateTimeUnit.DAY)
            alerts.forDay(day(date)).filterTo(result) { it.atMillis > nowMillis && it.atMillis < horizon }
            if (result.size >= limit) {
                val midnight = date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone).toEpochMilliseconds()
                if (result.count { it.atMillis < midnight } >= limit) break
            }
        }
        result.sortBy { it.atMillis }
        return if (result.size <= limit) result else result.take(limit)
    }
}

private const val DHUHR = 1

// The sun rises and sets every day up to about 65.7° (the polar circle plus refraction); 65° keeps a margin.
private const val POLAR_LATITUDE = 65.0
private const val MINUTE_MILLIS = 60_000L

/** Today's times for settings not saved yet: the preview of a sheet. */
internal fun todayTimes(
    settings: ReminderSettings,
    nowMillis: Long,
): List<PrayerTime> = PrayerPlanner(settings).days(nowMillis, 1).single().prayers

/** The method «تلقائي» resolves to the one of the place. */
internal fun ReminderSettings.method(place: PrayerPlace = place()): PrayerMethod =
    when (method) {
        AUTO_METHOD -> prayerMethods.getValue(place.method)
        CUSTOM_METHOD -> customMethod(customFajr, customIsha)
        else -> prayerMethods.getValue(method)
    }
