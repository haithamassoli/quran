package com.haithamassoli.aywabayan.core.reminders

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * What the reader chose. [adjustments] and [iqama] hold one value per prayer, Fajr to Isha: minutes added to the
 * calculated time, and minutes from the adhan to the iqama.
 */
@Serializable
data class ReminderSettings(
    val city: String = "Amman",
    val device: DevicePlace? = null,
    val method: String = AUTO_METHOD,
    val customFajr: Double = DEFAULT_FAJR_ANGLE,
    val customIsha: Double = DEFAULT_ISHA_ANGLE,
    val hanafi: Boolean = false,
    val adjustments: List<Int> = NO_ADJUSTMENTS,
    val iqama: List<Int> = DEFAULT_IQAMA,
    val jumuah: Boolean = true,
    val liveWidget: Boolean = isAppleHost,
    val prayers: Set<Int> = emptySet(),
    val beforeMinutes: Int = 0,
    val iqamaAlert: Boolean = false,
    val morning: Boolean = false,
    val evening: Boolean = false,
    val afterPrayer: Boolean = false,
    val dailyCount: Int = 0,
    val dailyKinds: Set<String> = dailyClips.toSet(),
    val night: Boolean = false,
    val friday: Boolean = false,
    val prayerSound: String = BY_PRAYER,
    val reminderSound: String = SPOKEN,
    val prayerOverSilent: Boolean = false,
    val dhikrOverSilent: Boolean = false,
    val livePrayer: Boolean = false,
    /** The reminder for the portion of «حفظي»: some time after [portionPrayer], or at [portionMinute] of the day. */
    val portion: Boolean = false,
    val portionPrayer: Int? = 0,
    val portionMinute: Int = DEFAULT_PORTION,
    /** What the record of memorization last said ([knowing]), as the planner cannot read it. */
    val portionDays: Set<Int> = (0..SATURDAY).toSet(),
    val portionDoneDay: Int? = null,
    /** The reminder for «وردي», set as the one above. */
    val wird: Boolean = false,
    val wirdPrayer: Int? = ISHA_INDEX,
    val wirdMinute: Int = DEFAULT_WIRD,
    /** The surahs whose time the reader chose, by their number: see [surahTime]. */
    val wirdSurahs: Map<Int, ReminderTime?> = emptyMap(),
    /** What each of the coming days asks for: a day that asks for nothing, or has it all, is not among them. */
    val wirdDays: List<WirdAlert> = emptyList(),
    /** Both portions are paused before this day, by the reader's own choice. */
    val quietUntil: Int? = null,
) {
    val enabled: Boolean
        get() =
            prayers.isNotEmpty() || morning || evening || afterPrayer || dailyCount > 0 || night || friday ||
                portion || wird
}

/**
 * What the reminders of «وردي» on [day] were planned with, but for what the day itself asks, which changes as the reader
 * reads. While it stays the same, one that went because its portion was done can come back as it was.
 */
fun ReminderSettings.plannedApartFrom(day: Int): String =
    writeSettings(copy(wirdDays = wirdDays.filter { it.day > day }, portionDays = emptySet(), portionDoneDay = null))

/** Some time after [prayer], or at the [minute] of the day without one. */
@Serializable
data class ReminderTime(
    val prayer: Int?,
    val minute: Int = 0,
)

/** What the reminder of «وردي» says of one [part] of it on [day], days since 1970-01-01. */
@Serializable
data class WirdAlert(
    val day: Int,
    val body: String,
    /** Part of it is read from a mushaf, so the reader may have read it from a printed one. */
    val mushaf: Boolean = true,
    /** The wirds it is about ([WirdAsk.part]). Empty for all of the day, as versions that knew no parts saved it. */
    val part: String = "",
)

private const val MAX_COUNT = 32
private const val MAX_OFFSET = 30
internal const val ISHA_INDEX = 4
private const val PRAYER_COUNT = 5
private const val DEFAULT_FAJR_ANGLE = 18.0
private const val DEFAULT_ISHA_ANGLE = 17.0
private const val DEFAULT_PORTION = 20 * 60
private const val DEFAULT_WIRD = 21 * 60
private const val MINUTES_PER_DAY = 24 * 60

/** The last weekday, counted from Sunday as the plan of «حفظي» counts them. */
private const val SATURDAY = 6

/** Minutes a calculated time may be moved either way. */
const val MAX_ADJUSTMENT = 30

/** Minutes from the adhan to the iqama. */
const val MAX_IQAMA = 60
val NO_ADJUSTMENTS = List(PRAYER_COUNT) { 0 }

// Common mosque practice: a longer wait at Fajr, a short one at Maghrib.
val DEFAULT_IQAMA = listOf(20, 15, 15, 5, 15)
private val format = Json { ignoreUnknownKeys = true }

/** The text to store: only what differs from the defaults. */
fun writeSettings(settings: ReminderSettings): String = format.encodeToString(settings)

/** The settings stored as [json], or the defaults when it cannot be planned from with these [cities]. */
fun readSettings(
    json: String,
    cities: PrayerCities,
): ReminderSettings =
    try {
        val saved = format.decodeFromString<ReminderSettings>(json).migrated(format.parseToJsonElement(json).jsonObject)
        require(saved.city in cities.byId || (saved.city == DEVICE_CITY && saved.device?.valid() == true))
        require(
            saved.method in methodKeys && saved.customFajr in MIN_ANGLE..MAX_ANGLE &&
                saved.customIsha in MIN_ANGLE..MAX_ANGLE,
        )
        require(saved.prayers.all { it in 0..ISHA_INDEX } && saved.dailyCount in 0..MAX_COUNT)
        require(saved.dailyKinds.isNotEmpty() && dailyClips.containsAll(saved.dailyKinds))
        require(saved.beforeMinutes in 0..MAX_OFFSET)
        require(
            saved.adjustments.size == PRAYER_COUNT && saved.adjustments.all { it in -MAX_ADJUSTMENT..MAX_ADJUSTMENT },
        )
        require(saved.iqama.size == PRAYER_COUNT && saved.iqama.all { it in 0..MAX_IQAMA })
        require(isTime(saved.portionPrayer, saved.portionMinute) && isTime(saved.wirdPrayer, saved.wirdMinute))
        require(saved.wirdSurahs.values.all { it == null || isTime(it.prayer, it.minute) })
        saved
    } catch (_: IllegalArgumentException) {
        // A corrupt preference must not schedule alerts for a different city.
        ReminderSettings()
    }

private fun isTime(
    prayer: Int?,
    minute: Int,
) = (prayer == null || prayer in 0..ISHA_INDEX) && minute in 0..<MINUTES_PER_DAY

/** Before each prayer had its own iqama, one number of minutes (0 for off) served all five and the reminder. */
private fun ReminderSettings.migrated(saved: JsonObject): ReminderSettings {
    val minutes = saved["iqamaMinutes"]?.jsonPrimitive?.int
    val earlier = "iqama" !in saved && minutes != null && minutes in 1..MAX_OFFSET
    return if (earlier) copy(iqama = List(PRAYER_COUNT) { minutes }, iqamaAlert = true) else this
}
