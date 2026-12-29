package com.haithamassoli.aywabayan.core.reminders

import com.batoulapps.adhan2.Coordinates
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A city of `files/prayer_cities.tsv`, which `tools/prayer-cities/build.py` makes from GeoNames. Its [id] is what the
 * settings store, so a city keeps its id when the file is rebuilt. The same zone drives prayer times, widget rollover
 * and fixed local alerts.
 */
data class PrayerCity(
    val id: String,
    val name: String,
    val country: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val zone: String,
    /** Its names in Latin script: the spelling of cities.txt, GeoNames' and the id («Mecca Makkah»). */
    val latin: String,
) {
    internal val coordinates = Coordinates(latitude, longitude)

    /** The method its country's authority publishes, or the closest one this app knows. */
    val method: String get() = countryMethods[countryCode] ?: "mwl"

    /** The name, folded the way [searchKey] folds a query. */
    internal val nameKey: String by lazy { searchKey(name) }

    /** The name, its country and its Latin names, folded the same way. */
    internal val searchText: String by lazy { searchKey("$name $country $latin") }
}

private const val COLUMNS = 8

/** The cities of [tsv], the text of `files/prayer_cities.tsv`. Reading it takes a while, so a host keeps one of these. */
class PrayerCities(
    tsv: String,
) {
    val byId: Map<String, PrayerCity> =
        tsv
            .lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val cells = line.split('\t')
                require(cells.size == COLUMNS) { "Malformed city: $line" }
                PrayerCity(
                    id = cells[0],
                    name = cells[1],
                    country = cells[2],
                    countryCode = cells[3],
                    latitude = cells[4].toDouble(),
                    longitude = cells[5].toDouble(),
                    zone = cells[6],
                    latin = cells[7],
                )
            }.associateBy { it.id }

    /** The list a reader picks from, in Arabic alphabetical order. */
    val sorted: List<PrayerCity> by lazy { byId.values.sortedBy { it.nameKey } }

    /**
     * The city that tells where the phone is. A zone is set per country, so the nearest city in the phone's own [zone]
     * keeps a town at a border in its country: Kehl, by Strasbourg, gets a German city and the German method.
     */
    internal fun nearest(
        coordinates: Coordinates,
        zone: String? = null,
    ): PrayerCity {
        val nearest = byId.values.minBy { it.coordinates.kilometresTo(coordinates) }
        val local =
            byId.values
                .filter { it.zone == zone }
                .minByOrNull { it.coordinates.kilometresTo(coordinates) }
                ?.takeIf { it.coordinates.kilometresTo(coordinates) <= SAME_ZONE_KM }
        return local ?: nearest
    }

    /**
     * Cities whose name, country or English name hold every word of [query]. Names that start with the query come
     * first, then names that hold it, then the cities of a matching country: «عمان» is Amman before the cities of Oman.
     */
    fun search(query: String): List<PrayerCity> {
        val words = searchKey(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return sorted
        return sorted
            .filter { city -> words.all { it in city.searchText } }
            .sortedBy { city ->
                when {
                    city.nameKey.startsWith(words.first()) -> 0
                    words.any { it in city.nameKey } -> 1
                    else -> 2
                }
            }
    }
}

private val countryMethods =
    mapOf(
        "JO" to "jordan",
        "SA" to "makkah",
        "YE" to "makkah",
        "AE" to "dubai",
        "OM" to "dubai",
        "BH" to "dubai",
        "KW" to "kuwait",
        "QA" to "qatar",
        "EG" to "egypt",
        "SD" to "egypt",
        "SS" to "egypt",
        "LY" to "egypt",
        "TN" to "tunisia",
        "DZ" to "algeria",
        "MA" to "morocco",
        "EH" to "morocco",
        "TR" to "turkey",
        "IR" to "tehran",
        "PK" to "karachi",
        "IN" to "karachi",
        "BD" to "karachi",
        "AF" to "karachi",
        "LK" to "karachi",
        "MY" to "singapore",
        "ID" to "singapore",
        "SG" to "singapore",
        "BN" to "singapore",
        "US" to "isna",
        "CA" to "isna",
        "FR" to "uoif",
        "RU" to "russia",
    )

private const val EARTH_KM = 6371.0
private const val HALF_CIRCLE = 180.0

/** Great-circle distance: enough to name the city a phone is in, not to navigate. */
internal fun Coordinates.kilometresTo(other: Coordinates): Double {
    fun rad(degrees: Double) = degrees * PI / HALF_CIRCLE
    val dLat = rad(other.latitude - latitude)
    val dLon = rad(other.longitude - longitude)
    val a = sin(dLat / 2).pow(2) + cos(rad(latitude)) * cos(rad(other.latitude)) * sin(dLon / 2).pow(2)
    return 2 * EARTH_KM * asin(sqrt(a))
}

// A city this far from the phone in its own time zone still tells the country better than a nearer one across a
// border; farther than that, the phone's zone may just not have been changed after a flight.
private const val SAME_ZONE_KM = 500.0

/**
 * Fold the spellings a reader may type for the same name: hamza on alif, taa marbuta, alif maqsura, tatweel and
 * diacritics, and Latin case.
 */
private fun searchKey(text: String): String =
    buildString(text.length) {
        for (char in text.lowercase()) {
            when (char) {
                'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                'ة' -> append('ه')
                'ى' -> append('ي')
                'ؤ' -> append('و')
                'ئ' -> append('ي')
                'ـ' -> Unit
                in '\u064B'..'\u0652' -> Unit
                else -> append(char)
            }
        }
    }
