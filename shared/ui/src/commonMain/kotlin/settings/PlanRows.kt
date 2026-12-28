package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.HifzViewModel
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.navigation.HifzPlanRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.WirdPlansRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_paused_title
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_pages_map
import com.haithamassoli.aywabayan.ui.resources.settings_hifz_cycle
import com.haithamassoli.aywabayan.ui.resources.settings_hifz_plan
import com.haithamassoli.aywabayan.ui.resources.settings_hifz_start
import com.haithamassoli.aywabayan.ui.resources.settings_wird_start
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.resources.wird_week_sum
import com.haithamassoli.aywabayan.ui.wird.DAYS_IN_WEEK
import com.haithamassoli.aywabayan.ui.wird.WirdOne
import com.haithamassoli.aywabayan.ui.wird.WirdShown
import com.haithamassoli.aywabayan.ui.wird.WirdViewModel
import com.haithamassoli.aywabayan.ui.wird.asks
import com.haithamassoli.aywabayan.ui.wird.name
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «وردي» and «خطة الحفظ», each with what it asks of the reader now. They open the screens those are changed on, the
 * ones «وردي» and «حفظي» open themselves, or the first question where nothing was begun.
 */
@Composable
internal fun PlanRows(
    open: (Route) -> Unit,
    wirds: WirdViewModel = koinViewModel(),
    hifz: HifzViewModel = koinViewModel(),
) {
    val wird by wirds.state.collectAsStateWithLifecycle()
    val now by hifz.state.collectAsStateWithLifecycle()
    Setting(SettingId.WIRD) {
        SettingsRow(
            title = stringResource(Res.string.wird_title),
            // Without a line until the record is read: «ابدأ» would be wrong for who has begun.
            summary = wird?.let { it.asked() ?: stringResource(Res.string.settings_wird_start) },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
            icon = Res.drawable.ic_menu_book,
            onClick = { open(if (wird?.current.isNullOrEmpty()) WirdRoute else WirdPlansRoute) },
        )
    }
    Setting(SettingId.HIFZ_PLAN) {
        val record = now?.record
        SettingsRow(
            title = stringResource(Res.string.settings_hifz_plan),
            summary =
                record?.let {
                    if (it.started) it.plan.asked() else stringResource(Res.string.settings_hifz_start)
                },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
            icon = Res.drawable.ic_pages_map,
            onClick = { open(if (record?.started == true) HifzPlanRoute else HifzRoute()) },
        )
    }
}

/**
 * «القراءة: ١٥ دقيقة في اليوم», the names alone when there are several, that they are paused, or `null` when there is none.
 */
@Composable
private fun WirdShown.asked(): String? {
    val names = current.map { it.name() }
    val rate = record.khatma?.rate
    val one =
        when (val only = current.singleOrNull()) {
            null -> null

            // What it asks of a day: the list of wirds says how far it is.
            WirdOne(WirdKind.KHATMA) -> rate?.let { stringResource(Res.string.wird_a_day, counted(it, PageForms)) }

            else -> asks(only)
        }
    return when {
        names.isEmpty() -> null
        on.paused -> stringResource(Res.string.wird_paused)
        one != null -> "${names.single()}: $one"
        else -> names.joinToString("، ")
    }
}

/** «٣٠ دقيقة في اليوم، ٥ أيام في الأسبوع». */
@Composable
private fun HifzPlan.asked(): String {
    val review =
        cycle?.let { stringResource(Res.string.settings_hifz_cycle, counted(it, DayForms)) }
            ?: stringResource(Res.string.wird_a_day, counted(minutes, MinuteForms))
    return when {
        paused -> stringResource(Res.string.hifz_paused_title)
        weekdays.size == DAYS_IN_WEEK -> review
        else -> "$review، ${stringResource(Res.string.wird_week_sum, counted(weekdays.size, DayForms))}"
    }
}
