package com.haithamassoli.aywabayan.ui.reminders

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.PrayerAdjustments
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.method_algeria
import com.haithamassoli.aywabayan.ui.resources.method_algeria_region
import com.haithamassoli.aywabayan.ui.resources.method_auto
import com.haithamassoli.aywabayan.ui.resources.method_custom
import com.haithamassoli.aywabayan.ui.resources.method_dubai
import com.haithamassoli.aywabayan.ui.resources.method_dubai_region
import com.haithamassoli.aywabayan.ui.resources.method_egypt
import com.haithamassoli.aywabayan.ui.resources.method_egypt_region
import com.haithamassoli.aywabayan.ui.resources.method_isna
import com.haithamassoli.aywabayan.ui.resources.method_isna_region
import com.haithamassoli.aywabayan.ui.resources.method_jafari
import com.haithamassoli.aywabayan.ui.resources.method_jafari_region
import com.haithamassoli.aywabayan.ui.resources.method_jordan
import com.haithamassoli.aywabayan.ui.resources.method_jordan_region
import com.haithamassoli.aywabayan.ui.resources.method_karachi
import com.haithamassoli.aywabayan.ui.resources.method_karachi_region
import com.haithamassoli.aywabayan.ui.resources.method_kuwait
import com.haithamassoli.aywabayan.ui.resources.method_kuwait_region
import com.haithamassoli.aywabayan.ui.resources.method_makkah
import com.haithamassoli.aywabayan.ui.resources.method_makkah_region
import com.haithamassoli.aywabayan.ui.resources.method_moonsighting
import com.haithamassoli.aywabayan.ui.resources.method_moonsighting_region
import com.haithamassoli.aywabayan.ui.resources.method_morocco
import com.haithamassoli.aywabayan.ui.resources.method_morocco_region
import com.haithamassoli.aywabayan.ui.resources.method_mwl
import com.haithamassoli.aywabayan.ui.resources.method_mwl_region
import com.haithamassoli.aywabayan.ui.resources.method_qatar
import com.haithamassoli.aywabayan.ui.resources.method_qatar_region
import com.haithamassoli.aywabayan.ui.resources.method_russia
import com.haithamassoli.aywabayan.ui.resources.method_russia_region
import com.haithamassoli.aywabayan.ui.resources.method_singapore
import com.haithamassoli.aywabayan.ui.resources.method_singapore_region
import com.haithamassoli.aywabayan.ui.resources.method_tehran
import com.haithamassoli.aywabayan.ui.resources.method_tehran_region
import com.haithamassoli.aywabayan.ui.resources.method_tunisia
import com.haithamassoli.aywabayan.ui.resources.method_tunisia_region
import com.haithamassoli.aywabayan.ui.resources.method_turkey
import com.haithamassoli.aywabayan.ui.resources.method_turkey_region
import com.haithamassoli.aywabayan.ui.resources.method_uoif
import com.haithamassoli.aywabayan.ui.resources.method_uoif_region
import org.jetbrains.compose.resources.StringResource

/**
 * A published way to place Fajr and Isha (and, for the Shia methods, Maghrib) by the sun's depression below the
 * horizon. [maghribAngle] is null where Maghrib is sunset; adhan2 has no such parameter, so the planner places it as an
 * Isha of that angle.
 */
internal class PrayerMethod(
    val name: StringResource,
    val region: StringResource?,
    val parameters: CalculationParameters,
    val maghribAngle: Double? = null,
)

internal const val AUTO_METHOD = "auto"
internal const val CUSTOM_METHOD = "custom"

private fun angles(
    fajr: Double,
    isha: Double,
    adjustments: PrayerAdjustments = PrayerAdjustments(),
) = CalculationParameters(fajrAngle = fajr, ishaAngle = isha, methodAdjustments = adjustments)

/** In the order the method sheet lists them, after «تلقائي»: the Arab world first, then by region. */
internal val prayerMethods: Map<String, PrayerMethod> =
    linkedMapOf(
        // Approximate Amman's elevated western horizon. Local Awqaf tables include per-zone corrections
        // beyond the two 18-degree twilight angles, so this preset is explicitly labelled approximate.
        "jordan" to
            PrayerMethod(
                Res.string.method_jordan,
                Res.string.method_jordan_region,
                CalculationMethod.KARACHI.parameters.copy(methodAdjustments = PrayerAdjustments(maghrib = 6)),
            ),
        "makkah" to
            PrayerMethod(
                Res.string.method_makkah,
                Res.string.method_makkah_region,
                CalculationMethod.UMM_AL_QURA.parameters,
            ),
        "egypt" to
            PrayerMethod(
                Res.string.method_egypt,
                Res.string.method_egypt_region,
                CalculationMethod.EGYPTIAN.parameters,
            ),
        "mwl" to
            PrayerMethod(
                Res.string.method_mwl,
                Res.string.method_mwl_region,
                CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters,
            ),
        "dubai" to
            PrayerMethod(Res.string.method_dubai, Res.string.method_dubai_region, CalculationMethod.DUBAI.parameters),
        "kuwait" to
            PrayerMethod(
                Res.string.method_kuwait,
                Res.string.method_kuwait_region,
                CalculationMethod.KUWAIT.parameters,
            ),
        "qatar" to
            PrayerMethod(Res.string.method_qatar, Res.string.method_qatar_region, CalculationMethod.QATAR.parameters),
        "tunisia" to PrayerMethod(Res.string.method_tunisia, Res.string.method_tunisia_region, angles(18.0, 18.0)),
        "algeria" to PrayerMethod(Res.string.method_algeria, Res.string.method_algeria_region, angles(18.0, 17.0)),
        "morocco" to PrayerMethod(Res.string.method_morocco, Res.string.method_morocco_region, angles(19.0, 17.0)),
        "turkey" to
            PrayerMethod(
                Res.string.method_turkey,
                Res.string.method_turkey_region,
                CalculationMethod.TURKEY.parameters,
            ),
        "karachi" to
            PrayerMethod(
                Res.string.method_karachi,
                Res.string.method_karachi_region,
                CalculationMethod.KARACHI.parameters,
            ),
        "singapore" to
            PrayerMethod(
                Res.string.method_singapore,
                Res.string.method_singapore_region,
                CalculationMethod.SINGAPORE.parameters,
            ),
        "isna" to
            PrayerMethod(
                Res.string.method_isna,
                Res.string.method_isna_region,
                CalculationMethod.NORTH_AMERICA.parameters,
            ),
        "moonsighting" to
            PrayerMethod(
                Res.string.method_moonsighting,
                Res.string.method_moonsighting_region,
                CalculationMethod.MOON_SIGHTING_COMMITTEE.parameters,
            ),
        "uoif" to PrayerMethod(Res.string.method_uoif, Res.string.method_uoif_region, angles(12.0, 12.0)),
        "russia" to PrayerMethod(Res.string.method_russia, Res.string.method_russia_region, angles(16.0, 15.0)),
        "tehran" to
            PrayerMethod(
                Res.string.method_tehran,
                Res.string.method_tehran_region,
                angles(17.7, 14.0),
                maghribAngle = 4.5,
            ),
        "jafari" to
            PrayerMethod(
                Res.string.method_jafari,
                Res.string.method_jafari_region,
                angles(16.0, 14.0),
                maghribAngle = 4.0,
            ),
    )

/** Every key a reader can store: [AUTO_METHOD], the presets and [CUSTOM_METHOD]. */
internal val methodKeys: List<String> = listOf(AUTO_METHOD) + prayerMethods.keys + CUSTOM_METHOD

internal fun methodName(key: String): StringResource =
    when (key) {
        AUTO_METHOD -> Res.string.method_auto
        CUSTOM_METHOD -> Res.string.method_custom
        else -> prayerMethods.getValue(key).name
    }

internal const val MIN_ANGLE = 10.0
internal const val MAX_ANGLE = 20.0
internal const val ANGLE_STEP = 0.5

internal fun customMethod(
    fajr: Double,
    isha: Double,
) = PrayerMethod(Res.string.method_custom, null, angles(fajr, isha))
