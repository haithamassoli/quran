package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.reminders.DEVICE_CITY
import com.haithamassoli.aywabayan.core.reminders.PrayerTime
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust_none
import com.haithamassoli.aywabayan.ui.resources.reminders_device_place
import com.haithamassoli.aywabayan.ui.resources.reminders_display
import com.haithamassoli.aywabayan.ui.resources.reminders_estimate
import com.haithamassoli.aywabayan.ui.resources.reminders_hanafi
import com.haithamassoli.aywabayan.ui.resources.reminders_hanafi_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_summary
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_times
import com.haithamassoli.aywabayan.ui.resources.reminders_jumuah
import com.haithamassoli.aywabayan.ui.resources.reminders_jumuah_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_method
import org.jetbrains.compose.resources.stringResource

/** «حساب المواقيت»: how the times are calculated, the reader's corrections to them and what they are called. */
@Composable
internal fun CalculationSettings(
    settings: ReminderSettings,
    prayers: List<PrayerTime>,
    open: (PrayerSheet) -> Unit,
) {
    Setting(SettingId.METHOD) {
        SettingsRow(
            title = stringResource(Res.string.reminders_method),
            summary = methodSummary(settings),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
            onClick = { open(PrayerSheet.METHOD) },
        )
    }
    Setting(SettingId.HANAFI) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_hanafi),
            summary = stringResource(Res.string.reminders_hanafi_hint),
            checked = settings.hanafi,
            onCheckedChange = { Reminders.save(settings.copy(hanafi = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 4),
        )
    }
    Setting(SettingId.ADJUST) {
        SettingsRow(
            title = stringResource(Res.string.reminders_adjust),
            summary = adjustmentSummary(settings, prayers),
            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 4),
            onClick = { open(PrayerSheet.ADJUST) },
        )
    }
    // Its reminder sits with the other prayer alerts.
    Setting(SettingId.IQAMA_TIMES) {
        SettingsRow(
            title = stringResource(Res.string.reminders_iqama_times),
            summary =
                stringResource(
                    Res.string.reminders_iqama_summary,
                    settings.iqama.joinToString("، ") { it.displayNumber() },
                ),
            shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
            onClick = { open(PrayerSheet.IQAMA) },
        )
    }
    SettingsNote(Res.string.reminders_estimate)
    NamingSettings(settings)
}

@Composable
internal fun locationSummary(settings: ReminderSettings): String {
    val place = placeLabel(settings)
    return if (settings.city == DEVICE_CITY) stringResource(Res.string.reminders_device_place, place) else place
}

/** «الفجر +٢، العشاء −١», or «دون تعديل». */
@Composable
private fun adjustmentSummary(
    settings: ReminderSettings,
    prayers: List<PrayerTime>,
): String {
    val changed = settings.adjustments.withIndex().filter { it.value != 0 }
    if (changed.isEmpty()) return stringResource(Res.string.reminders_adjust_none)
    return changed.joinToString("، ") { (index, minutes) -> "${prayers[index].name} ${signed(minutes)}" }
}

/** What the times are called: in the alerts, on the widgets and on the Lock Screen. */
@Composable
private fun NamingSettings(settings: ReminderSettings) {
    SettingsCategory(stringResource(Res.string.reminders_display))
    Setting(SettingId.JUMUAH) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_jumuah),
            summary = stringResource(Res.string.reminders_jumuah_hint),
            checked = settings.jumuah,
            onCheckedChange = { Reminders.save(settings.copy(jumuah = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        )
    }
}
