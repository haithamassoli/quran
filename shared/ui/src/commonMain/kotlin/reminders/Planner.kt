package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.PrayerCities
import com.haithamassoli.aywabayan.core.reminders.PrayerPlace
import com.haithamassoli.aywabayan.core.reminders.PrayerPlanner
import com.haithamassoli.aywabayan.core.reminders.PrayerTime
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.ReminderText
import com.haithamassoli.aywabayan.core.reminders.ReminderWords
import com.haithamassoli.aywabayan.core.reminders.place
import com.haithamassoli.aywabayan.core.reminders.readSettings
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
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
import com.haithamassoli.aywabayan.ui.resources.prayer_jumuah
import com.haithamassoli.aywabayan.ui.resources.reminders_after_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_widget
import com.haithamassoli.aywabayan.ui.resources.reminders_evening
import com.haithamassoli.aywabayan.ui.resources.reminders_friday
import com.haithamassoli.aywabayan.ui.resources.reminders_morning
import com.haithamassoli.aywabayan.ui.resources.reminders_my_location
import com.haithamassoli.aywabayan.ui.resources.reminders_night
import com.haithamassoli.aywabayan.ui.resources.wird_alert_and
import com.haithamassoli.aywabayan.ui.resources.wird_alert_title
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray

// The planner of shared/core with what the app bundles for it: the cities and the words.

// Native receivers and widgets need the cities without a Compose window, like the reminder text: read the bundled
// file once, on first use, before any loop that plans days.
internal val prayerCities: PrayerCities by lazy {
    PrayerCities(runBlocking { Res.readBytes("files/prayer_cities.tsv") }.decodeToString())
}

// Native receivers need Arabic content even without a Compose window. Read the bundled resources
// once on first use, outside the loop that fills the notification queue and WidgetKit timeline.
internal val reminderText: ReminderText by lazy {
    runBlocking {
        suspend fun words(
            title: StringResource,
            body: StringResource,
        ) = ReminderWords(getString(title), getString(body))
        ReminderText(
            prayers = getStringArray(Res.array.alert_prayers),
            adhkar = getStringArray(Res.array.alert_adhkar),
            duas = getStringArray(Res.array.alert_duas),
            am = getString(Res.string.bookmark_time_am),
            pm = getString(Res.string.bookmark_time_pm),
            jumuah = getString(Res.string.prayer_jumuah),
            myLocation = getString(Res.string.reminders_my_location),
            prayer = getString(Res.string.alert_prayer),
            now = getString(Res.string.alert_now),
            before = getString(Res.string.alert_before),
            iqama = getString(Res.string.alert_iqama),
            morning = words(Res.string.reminders_morning, Res.string.alert_morning),
            evening = words(Res.string.reminders_evening, Res.string.alert_evening),
            afterPrayer = words(Res.string.reminders_after_prayer, Res.string.alert_after),
            night = words(Res.string.reminders_night, Res.string.alert_sleep),
            friday = words(Res.string.reminders_friday, Res.string.alert_friday),
            dhikrTitle = getString(Res.string.reminders_dhikr_widget),
            portion = words(Res.string.alert_portion, Res.string.alert_portion_body),
            wirdTitle = getString(Res.string.wird_alert_title),
            wirdAnd = getString(Res.string.wird_alert_and),
        )
    }
}

internal fun prayerPlanner(
    settings: ReminderSettings,
    text: ReminderText = reminderText,
) = PrayerPlanner(settings, text, prayerCities, ReminderDigits.western)

/** Today's times for settings not saved yet: the preview of a sheet. */
internal fun todayTimes(
    settings: ReminderSettings,
    nowMillis: Long,
): List<PrayerTime> = prayerPlanner(settings).days(nowMillis, 1).single().prayers

internal fun ReminderSettings.place(): PrayerPlace = prayerCities.place(this)

internal fun readSettings(json: String): ReminderSettings = readSettings(json, prayerCities)
