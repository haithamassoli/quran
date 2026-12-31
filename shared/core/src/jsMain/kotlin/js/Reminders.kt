@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.reminders.PrayerCities
import com.haithamassoli.aywabayan.core.reminders.PrayerPlanner
import com.haithamassoli.aywabayan.core.reminders.ReminderDay
import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.ReminderText
import com.haithamassoli.aywabayan.core.reminders.ReminderTime
import com.haithamassoli.aywabayan.core.reminders.methodKey
import com.haithamassoli.aywabayan.core.reminders.methodKeys
import com.haithamassoli.aywabayan.core.reminders.place
import com.haithamassoli.aywabayan.core.reminders.readSettings
import com.haithamassoli.aywabayan.core.reminders.surahTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * JavaScript knows no time zone but its own until this package is loaded, which gives js-joda the others. Only this file
 * may load it: it is large, and just the reminders need it.
 *
 * Every zone is unpacked before the first plan, so this is the package's table of 30 years back and 30 ahead: the whole
 * one, since the 19th century, blocks the page several times as long. Outside those years it gives wrong offsets
 * without an error, so nothing but the coming reminders may use it, and a test keeps the years ahead covered.
 */
@JsModule("@js-joda/timezone/dist/js-joda-timezone-60-year-range.esm.js")
private external object TimeZones

/**
 * The planner of the reminders with its cities and words, in memory between calls. Settings cross as the JSON of a
 * `ReminderSettings`; those that cannot be planned from count as the defaults.
 *
 * @param cities the text of `prayer_cities.tsv`.
 * @param text a `ReminderText`, as JSON.
 */
@JsExport
class ReminderBook(
    cities: String,
    text: String,
) {
    // Naming it is what makes the compiler import the package.
    @Suppress("unused")
    private val timeZones = TimeZones

    private val cities = PrayerCities(cities)
    private val text = json.decodeFromString(ReminderText.serializer(), text)

    private fun settings(stored: String) = readSettings(stored, cities)

    private fun planner(settings: String) = PrayerPlanner(settings(settings), text, cities, western = false)

    /** The `ReminderSettings` stored as this text, with every field; the defaults for an empty one. */
    fun read(stored: String): String = json.encodeToString(ReminderSettings.serializer(), settings(stored))

    /** The `ReminderDay` that [now], in milliseconds, falls on at the place of the settings. */
    fun day(
        settings: String,
        now: Double,
    ): String = json.encodeToString(ReminderDay.serializer(), planner(settings).days(now.toLong(), 1).single())

    /** Where the times are calculated: a `ReminderPlace`. */
    fun place(settings: String): String {
        val place = cities.place(settings(settings))
        return json.encodeToString(
            ReminderPlace.serializer(),
            ReminderPlace(place.name, place.country, place.latitude, place.longitude, place.zone),
        )
    }

    /** The key of the method in force, never `auto`: that of the place then. */
    fun method(settings: String): String = settings(settings).run { methodKey(cities.place(this)) }

    /** When [surah] is reminded of: a `ReminderTime`, or `null` for together with the other wirds. */
    fun surahTime(
        settings: String,
        surah: Int,
    ): String? = settings(settings).surahTime(surah)?.let { json.encodeToString(ReminderTime.serializer(), it) }

    /** The cities [query] finds, or all of them for a blank one. */
    fun cities(query: String): Array<ReminderCity> =
        cities.search(query).map { ReminderCity(it.id, it.name, it.country) }.toTypedArray()

    /** `ReminderEvent[]`, in order: the first [limit] after [now] within [days] days of the place, today the first. */
    fun events(
        settings: String,
        now: Double,
        days: Int,
        limit: Int,
    ): String =
        json.encodeToString(
            ListSerializer(ReminderEvent.serializer()),
            planner(settings).events(now.toLong(), days, limit),
        )
}

@JsExport
class ReminderCity internal constructor(
    val id: String,
    val name: String,
    val country: String,
)

/** [name] and [country] are those of the city; no name for a device that is in none of the list. */
@Serializable
private class ReminderPlace(
    val name: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val zone: String,
)

/** What the `method` of the settings can be, in the order to list them. */
@JsExport
fun reminderMethods(): Array<String> = methodKeys.toTypedArray()
