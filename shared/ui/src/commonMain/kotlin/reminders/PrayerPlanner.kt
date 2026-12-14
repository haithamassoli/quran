package com.haithamassoli.aywabayan.ui.reminders

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerAdjustments
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Match the Android and iOS calendar by stepping in local dates, never 24-hour intervals. */
internal class PrayerPlanner(
    private val settings: ReminderSettings,
    private val text: ReminderText = reminderText,
) {
    private val western = ReminderDigits.western
    private val am = text.string(Res.string.bookmark_time_am)
    private val pm = text.string(Res.string.bookmark_time_pm)
    private val city = locations.getValue(settings.city)
    private val zone = TimeZone.of(city.zone)
    private val method = settings.method.takeUnless { it == "auto" } ?: city.method
    private val parameters = parameters(method).copy(madhab = if (settings.hanafi) Madhab.HANAFI else Madhab.SHAFI)

    fun days(
        nowMillis: Long,
        count: Int,
    ): List<ReminderDay> {
        val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
        return List(count) { offset -> day(today.plus(offset, DateTimeUnit.DAY)) }
    }

    fun upcoming(
        nowMillis: Long,
        count: Int,
    ): LivePrayers {
        val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
        // Isha of the previous civil day can still be ahead at high latitudes.
        val prayers =
            generateSequence(today.plus(-1, DateTimeUnit.DAY)) { it.plus(1, DateTimeUnit.DAY) }
                .flatMap { day(it).prayers }
                .filter { it.atMillis > nowMillis }
                .take(count)
        return LivePrayers(text.string(city.name), prayers.toList())
    }

    private fun day(date: LocalDate): ReminderDay {
        val parts = DateComponents(date.year, date.month.number, date.day)
        val times = PrayerTimes(city.coordinates, parts, parameters)
        val prayers = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
        val index = date.toEpochDays()
        return ReminderDay(
            date.atStartOfDayIn(zone).toEpochMilliseconds(),
            text.string(city.name),
            prayers.mapIndexed { i, instant ->
                val local = instant.toLocalDateTime(zone).time
                PrayerTime(instant.toEpochMilliseconds(), text.prayers[i], local.clockLabel(am, pm, western = western))
            },
            text.adhkar[index.mod(text.adhkar.size)],
            text.duas[index.mod(text.duas.size)],
            settings.liveWidget,
            city.zone,
        )
    }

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

private val presets =
    mapOf(
        "mwl" to CalculationMethod.MUSLIM_WORLD_LEAGUE,
        "egypt" to CalculationMethod.EGYPTIAN,
        "makkah" to CalculationMethod.UMM_AL_QURA,
        "karachi" to CalculationMethod.KARACHI,
        "dubai" to CalculationMethod.DUBAI,
        "kuwait" to CalculationMethod.KUWAIT,
        "qatar" to CalculationMethod.QATAR,
        "turkey" to CalculationMethod.TURKEY,
        "isna" to CalculationMethod.NORTH_AMERICA,
        "singapore" to CalculationMethod.SINGAPORE,
    )

// Approximate Amman's elevated western horizon. Local Awqaf tables include per-zone corrections
// beyond the two 18-degree twilight angles, so this preset is explicitly labelled approximate.
private fun parameters(method: String) =
    if (method == "jordan") {
        CalculationMethod.KARACHI.parameters.copy(methodAdjustments = PrayerAdjustments(maghrib = 6))
    } else {
        presets.getValue(method).parameters
    }
