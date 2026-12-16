package com.haithamassoli.aywabayan.ui.reminders

import com.batoulapps.adhan2.Coordinates
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable

/** The [city] key that follows the phone's own position instead of a city of the list. */
internal const val DEVICE_CITY = "device"

/**
 * The last position the phone reported, rounded by the host to about a kilometre. [zone] is the phone's time zone
 * when it reported: the zone its clock and its alarms follow, which a city's zone may not match at a border.
 */
@Serializable
data class DevicePlace(
    val latitude: Double,
    val longitude: Double,
    val zone: String,
    val atMillis: Long,
)

private const val MAX_LATITUDE = 90.0
private const val MAX_LONGITUDE = 180.0

/** A stored position that can still be planned: on the globe, in a zone this phone knows. */
internal fun DevicePlace.valid(): Boolean =
    latitude in -MAX_LATITUDE..MAX_LATITUDE &&
        longitude in -MAX_LONGITUDE..MAX_LONGITUDE &&
        runCatching { TimeZone.of(zone) }.isSuccess

// Within this distance the phone is said to be in the nearest city of the list; farther away it is «موقعي».
private const val SAME_CITY_KM = 30.0

/** Where the times are calculated. [name] is null for a position away from any city of the list. */
internal class PrayerPlace(
    val name: String?,
    val country: String?,
    val coordinates: Coordinates,
    val zone: String,
    /** The method «تلقائي» picks here. */
    val method: String,
    val device: Boolean,
)

internal fun ReminderSettings.place(): PrayerPlace {
    val position = device
    if (city == DEVICE_CITY && position != null) {
        val coordinates = Coordinates(position.latitude, position.longitude)
        val nearest = nearestCity(coordinates, position.zone)
        val inside = nearest.coordinates.kilometresTo(coordinates) <= SAME_CITY_KM
        return PrayerPlace(
            name = nearest.name.takeIf { inside },
            country = nearest.country,
            coordinates = coordinates,
            zone = position.zone,
            method = nearest.method,
            device = true,
        )
    }
    val chosen = locations[city] ?: locations.getValue(ReminderSettings().city)
    return PrayerPlace(chosen.name, chosen.country, chosen.coordinates, chosen.zone, chosen.method, device = false)
}
