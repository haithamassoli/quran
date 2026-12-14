package com.haithamassoli.aywabayan.core.listening

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private const val DAY = 1440.0
private const val MINUTES_PER_DEGREE = 4.0
private const val RAD = PI / 180
private const val MAX_LATITUDE = 48.0
private const val FAJR = -18.0
private const val ISHA = -17.0
private const val HORIZON = -0.833

/**
 * A palette, never a prayer timetable. Estimate the solar angles at the time zone's reference city. Clamp
 * polar latitudes and limit twilight to a fraction of night so every colour still appears in midsummer.
 * Solar approximation: https://gml.noaa.gov/grad/solcalc/solareqns.PDF
 * Prayer angles and one-shadow Asr: https://praytimes.org/docs/calculation
 */
fun listeningSky(
    zoneId: String,
    offsetMinutes: Int,
    dayOfYear: Int,
    localMinutes: Int,
): Double {
    val city = zoneCentres[zoneId]
    val longitude = city?.second ?: offsetMinutes / MINUTES_PER_DEGREE
    val latitude = (city?.first ?: 0.0).coerceIn(-MAX_LATITUDE, MAX_LATITUDE) * RAD
    val orbit = SolarOrbit(dayOfYear)
    val noon = DAY / 2 + offsetMinutes - longitude * MINUTES_PER_DEGREE - orbit.equationOfTime

    fun angleMinutes(altitude: Double): Double {
        val cosine = (sin(altitude) - sin(latitude) * sin(orbit.tilt)) / (cos(latitude) * cos(orbit.tilt))
        return acos(cosine.coerceIn(-1.0, 1.0)) / RAD * MINUTES_PER_DEGREE
    }
    val daylight = angleMinutes(HORIZON * RAD)
    val twilightLimit = daylight + (DAY - 2 * daylight) / 3
    val dawn = minOf(angleMinutes(FAJR * RAD), twilightLimit)
    val dusk = minOf(angleMinutes(ISHA * RAD), twilightLimit)
    val asr = angleMinutes(atan(1 / (1 + tan(abs(latitude - orbit.tilt)))))
    val stops = listOf(-dawn, -daylight, 0.0, asr, daylight, dusk, (dusk + DAY - dawn) / 2, DAY - dawn)
    val minute = (localMinutes - noon + dawn).mod(DAY) - dawn
    val index = stops.indexOfLast { it <= minute }.coerceIn(0, stops.lastIndex - 1)
    return index + (minute - stops[index]) / (stops[index + 1] - stops[index])
}

// The constants are coefficients of NOAA's fractional-year series, in minutes and radians respectively.
@Suppress("MagicNumber")
private class SolarOrbit(
    day: Int,
) {
    private val angle = 2 * PI * (day - 1) / 365
    val equationOfTime =
        229.18 * (
            0.000075 + 0.001868 * cos(angle) - 0.032077 * sin(angle) -
                0.014615 * cos(2 * angle) - 0.040849 * sin(2 * angle)
        )
    val tilt =
        0.006918 - 0.399912 * cos(angle) + 0.070257 * sin(angle) -
            0.006758 * cos(2 * angle) + 0.000907 * sin(2 * angle) -
            0.002697 * cos(3 * angle) + 0.00148 * sin(3 * angle)
}
