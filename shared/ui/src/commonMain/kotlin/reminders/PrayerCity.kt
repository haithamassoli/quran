package com.haithamassoli.aywabayan.ui.reminders

import com.batoulapps.adhan2.Coordinates
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.city_amman
import com.haithamassoli.aywabayan.ui.resources.city_baghdad
import com.haithamassoli.aywabayan.ui.resources.city_beirut
import com.haithamassoli.aywabayan.ui.resources.city_cairo
import com.haithamassoli.aywabayan.ui.resources.city_casablanca
import com.haithamassoli.aywabayan.ui.resources.city_damascus
import com.haithamassoli.aywabayan.ui.resources.city_doha
import com.haithamassoli.aywabayan.ui.resources.city_dubai
import com.haithamassoli.aywabayan.ui.resources.city_istanbul
import com.haithamassoli.aywabayan.ui.resources.city_jakarta
import com.haithamassoli.aywabayan.ui.resources.city_jerusalem
import com.haithamassoli.aywabayan.ui.resources.city_karachi
import com.haithamassoli.aywabayan.ui.resources.city_kualalumpur
import com.haithamassoli.aywabayan.ui.resources.city_kuwait
import com.haithamassoli.aywabayan.ui.resources.city_london
import com.haithamassoli.aywabayan.ui.resources.city_mecca
import com.haithamassoli.aywabayan.ui.resources.city_medina
import com.haithamassoli.aywabayan.ui.resources.city_newyork
import com.haithamassoli.aywabayan.ui.resources.city_riyadh
import com.haithamassoli.aywabayan.ui.resources.method_auto
import com.haithamassoli.aywabayan.ui.resources.method_dubai
import com.haithamassoli.aywabayan.ui.resources.method_egypt
import com.haithamassoli.aywabayan.ui.resources.method_isna
import com.haithamassoli.aywabayan.ui.resources.method_jordan
import com.haithamassoli.aywabayan.ui.resources.method_karachi
import com.haithamassoli.aywabayan.ui.resources.method_kuwait
import com.haithamassoli.aywabayan.ui.resources.method_makkah
import com.haithamassoli.aywabayan.ui.resources.method_mwl
import com.haithamassoli.aywabayan.ui.resources.method_qatar
import com.haithamassoli.aywabayan.ui.resources.method_singapore
import com.haithamassoli.aywabayan.ui.resources.method_turkey
import org.jetbrains.compose.resources.StringResource

/** A city is an explicit choice. The same zone drives prayer times, widget rollover and fixed local alerts. */
internal data class PrayerCity(
    val name: StringResource,
    val coordinates: Coordinates,
    val zone: String,
    val method: String,
)

internal val locations =
    mapOf(
        "Amman" to PrayerCity(Res.string.city_amman, Coordinates(31.95, 35.93), "Asia/Amman", "jordan"),
        "Mecca" to PrayerCity(Res.string.city_mecca, Coordinates(21.42, 39.83), "Asia/Riyadh", "makkah"),
        "Medina" to PrayerCity(Res.string.city_medina, Coordinates(24.47, 39.61), "Asia/Riyadh", "makkah"),
        "Riyadh" to PrayerCity(Res.string.city_riyadh, Coordinates(24.71, 46.68), "Asia/Riyadh", "makkah"),
        "Jerusalem" to PrayerCity(Res.string.city_jerusalem, Coordinates(31.78, 35.23), "Asia/Jerusalem", "mwl"),
        "Cairo" to PrayerCity(Res.string.city_cairo, Coordinates(30.04, 31.24), "Africa/Cairo", "egypt"),
        "Dubai" to PrayerCity(Res.string.city_dubai, Coordinates(25.20, 55.27), "Asia/Dubai", "dubai"),
        "Kuwait" to PrayerCity(Res.string.city_kuwait, Coordinates(29.38, 47.98), "Asia/Kuwait", "kuwait"),
        "Doha" to PrayerCity(Res.string.city_doha, Coordinates(25.29, 51.53), "Asia/Qatar", "qatar"),
        "Baghdad" to PrayerCity(Res.string.city_baghdad, Coordinates(33.31, 44.37), "Asia/Baghdad", "mwl"),
        "Beirut" to PrayerCity(Res.string.city_beirut, Coordinates(33.89, 35.50), "Asia/Beirut", "mwl"),
        "Damascus" to PrayerCity(Res.string.city_damascus, Coordinates(33.51, 36.29), "Asia/Damascus", "mwl"),
        "Istanbul" to PrayerCity(Res.string.city_istanbul, Coordinates(41.01, 28.98), "Europe/Istanbul", "turkey"),
        "London" to PrayerCity(Res.string.city_london, Coordinates(51.51, -0.13), "Europe/London", "mwl"),
        "NewYork" to PrayerCity(Res.string.city_newyork, Coordinates(40.71, -74.01), "America/New_York", "isna"),
        "KualaLumpur" to
            PrayerCity(Res.string.city_kualalumpur, Coordinates(3.14, 101.69), "Asia/Kuala_Lumpur", "singapore"),
        "Jakarta" to PrayerCity(Res.string.city_jakarta, Coordinates(-6.21, 106.85), "Asia/Jakarta", "singapore"),
        "Karachi" to PrayerCity(Res.string.city_karachi, Coordinates(24.86, 67.01), "Asia/Karachi", "karachi"),
        "Casablanca" to PrayerCity(Res.string.city_casablanca, Coordinates(33.57, -7.59), "Africa/Casablanca", "mwl"),
    )

internal val calculationMethods =
    mapOf(
        "auto" to Res.string.method_auto,
        "jordan" to Res.string.method_jordan,
        "mwl" to Res.string.method_mwl,
        "egypt" to Res.string.method_egypt,
        "makkah" to Res.string.method_makkah,
        "karachi" to Res.string.method_karachi,
        "dubai" to Res.string.method_dubai,
        "kuwait" to Res.string.method_kuwait,
        "qatar" to Res.string.method_qatar,
        "turkey" to Res.string.method_turkey,
        "isna" to Res.string.method_isna,
        "singapore" to Res.string.method_singapore,
    )
