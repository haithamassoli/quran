package com.haithamassoli.aywabayan.core.reminders

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.PrayerAdjustments

/**
 * A published way to place Fajr and Isha (and, for the Shia methods, Maghrib) by the sun's depression below the
 * horizon. [maghribAngle] is null where Maghrib is sunset; adhan2 has no such parameter, so the planner places it as an
 * Isha of that angle.
 */
internal class PrayerMethod(
    val parameters: CalculationParameters,
    val maghribAngle: Double? = null,
)

const val AUTO_METHOD = "auto"
const val CUSTOM_METHOD = "custom"

private fun angles(
    fajr: Double,
    isha: Double,
) = CalculationParameters(fajrAngle = fajr, ishaAngle = isha)

/** In the order the method sheet lists them, after «تلقائي»: the Arab world first, then by region. */
internal val prayerMethods: Map<String, PrayerMethod> =
    linkedMapOf(
        // Approximate Amman's elevated western horizon. Local Awqaf tables include per-zone corrections
        // beyond the two 18-degree twilight angles, so this preset is explicitly labelled approximate.
        "jordan" to
            PrayerMethod(CalculationMethod.KARACHI.parameters.copy(methodAdjustments = PrayerAdjustments(maghrib = 6))),
        "makkah" to PrayerMethod(CalculationMethod.UMM_AL_QURA.parameters),
        "egypt" to PrayerMethod(CalculationMethod.EGYPTIAN.parameters),
        "mwl" to PrayerMethod(CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters),
        "dubai" to PrayerMethod(CalculationMethod.DUBAI.parameters),
        "kuwait" to PrayerMethod(CalculationMethod.KUWAIT.parameters),
        "qatar" to PrayerMethod(CalculationMethod.QATAR.parameters),
        "tunisia" to PrayerMethod(angles(18.0, 18.0)),
        "algeria" to PrayerMethod(angles(18.0, 17.0)),
        "morocco" to PrayerMethod(angles(19.0, 17.0)),
        "turkey" to PrayerMethod(CalculationMethod.TURKEY.parameters),
        "karachi" to PrayerMethod(CalculationMethod.KARACHI.parameters),
        "singapore" to PrayerMethod(CalculationMethod.SINGAPORE.parameters),
        "isna" to PrayerMethod(CalculationMethod.NORTH_AMERICA.parameters),
        "moonsighting" to PrayerMethod(CalculationMethod.MOON_SIGHTING_COMMITTEE.parameters),
        "uoif" to PrayerMethod(angles(12.0, 12.0)),
        "russia" to PrayerMethod(angles(16.0, 15.0)),
        "tehran" to PrayerMethod(angles(17.7, 14.0), maghribAngle = 4.5),
        "jafari" to PrayerMethod(angles(16.0, 14.0), maghribAngle = 4.0),
    )

/** Every key a reader can store: [AUTO_METHOD], the presets and [CUSTOM_METHOD]. */
val methodKeys: List<String> = listOf(AUTO_METHOD) + prayerMethods.keys + CUSTOM_METHOD

const val MIN_ANGLE = 10.0
const val MAX_ANGLE = 20.0
const val ANGLE_STEP = 0.5

/** The key of the method in force at [place]: «تلقائي» resolves to the one of the place. */
fun ReminderSettings.methodKey(place: PrayerPlace): String = if (method == AUTO_METHOD) place.method else method

internal fun ReminderSettings.method(place: PrayerPlace): PrayerMethod =
    when (val key = methodKey(place)) {
        CUSTOM_METHOD -> PrayerMethod(angles(customFajr, customIsha))
        else -> prayerMethods.getValue(key)
    }
