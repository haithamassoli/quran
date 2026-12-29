package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.AUTO_METHOD
import com.haithamassoli.aywabayan.core.reminders.CUSTOM_METHOD
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.methodKey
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

/** What the sheet calls a method, and who follows it. */
private class MethodLabel(
    val name: StringResource,
    val region: StringResource,
)

private val methodLabels =
    mapOf(
        "jordan" to MethodLabel(Res.string.method_jordan, Res.string.method_jordan_region),
        "makkah" to MethodLabel(Res.string.method_makkah, Res.string.method_makkah_region),
        "egypt" to MethodLabel(Res.string.method_egypt, Res.string.method_egypt_region),
        "mwl" to MethodLabel(Res.string.method_mwl, Res.string.method_mwl_region),
        "dubai" to MethodLabel(Res.string.method_dubai, Res.string.method_dubai_region),
        "kuwait" to MethodLabel(Res.string.method_kuwait, Res.string.method_kuwait_region),
        "qatar" to MethodLabel(Res.string.method_qatar, Res.string.method_qatar_region),
        "tunisia" to MethodLabel(Res.string.method_tunisia, Res.string.method_tunisia_region),
        "algeria" to MethodLabel(Res.string.method_algeria, Res.string.method_algeria_region),
        "morocco" to MethodLabel(Res.string.method_morocco, Res.string.method_morocco_region),
        "turkey" to MethodLabel(Res.string.method_turkey, Res.string.method_turkey_region),
        "karachi" to MethodLabel(Res.string.method_karachi, Res.string.method_karachi_region),
        "singapore" to MethodLabel(Res.string.method_singapore, Res.string.method_singapore_region),
        "isna" to MethodLabel(Res.string.method_isna, Res.string.method_isna_region),
        "moonsighting" to MethodLabel(Res.string.method_moonsighting, Res.string.method_moonsighting_region),
        "uoif" to MethodLabel(Res.string.method_uoif, Res.string.method_uoif_region),
        "russia" to MethodLabel(Res.string.method_russia, Res.string.method_russia_region),
        "tehran" to MethodLabel(Res.string.method_tehran, Res.string.method_tehran_region),
        "jafari" to MethodLabel(Res.string.method_jafari, Res.string.method_jafari_region),
    )

internal fun methodName(key: String): StringResource =
    when (key) {
        AUTO_METHOD -> Res.string.method_auto
        CUSTOM_METHOD -> Res.string.method_custom
        else -> methodLabels.getValue(key).name
    }

/** Where a method is followed that is neither «تلقائي» nor «مخصص». */
internal fun presetRegion(key: String): StringResource = methodLabels.getValue(key).region

/** The name of the method in force, never «تلقائي»: that of the place then. */
internal fun ReminderSettings.methodName(): StringResource = methodName(methodKey(place()))
