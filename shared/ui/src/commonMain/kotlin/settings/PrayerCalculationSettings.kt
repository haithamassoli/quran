package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.reminders.DEVICE_CITY
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import com.haithamassoli.aywabayan.ui.reminders.elapsedChoices
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust_none
import com.haithamassoli.aywabayan.ui.resources.reminders_calculation
import com.haithamassoli.aywabayan.ui.resources.reminders_device_place
import com.haithamassoli.aywabayan.ui.resources.reminders_display
import com.haithamassoli.aywabayan.ui.resources.reminders_elapsed
import com.haithamassoli.aywabayan.ui.resources.reminders_elapsed_duration
import com.haithamassoli.aywabayan.ui.resources.reminders_elapsed_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_estimate
import com.haithamassoli.aywabayan.ui.resources.reminders_hanafi
import com.haithamassoli.aywabayan.ui.resources.reminders_hanafi_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_countdown
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_countdown_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_summary
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_times
import com.haithamassoli.aywabayan.ui.resources.reminders_jumuah
import com.haithamassoli.aywabayan.ui.resources.reminders_jumuah_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_location
import com.haithamassoli.aywabayan.ui.resources.reminders_method
import com.haithamassoli.aywabayan.ui.resources.reminders_minutes
import com.haithamassoli.aywabayan.ui.resources.reminders_seconds
import com.haithamassoli.aywabayan.ui.resources.reminders_seconds_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_show_iqama
import com.haithamassoli.aywabayan.ui.resources.reminders_show_iqama_hint
import org.jetbrains.compose.resources.stringResource

/** Where and how the times are calculated, and the reader's corrections to them. */
@Composable
internal fun CalculationSettings(
    settings: ReminderSettings,
    prayers: List<PrayerTime>,
    open: (PrayerSheet) -> Unit,
) {
    SettingsCategory(stringResource(Res.string.reminders_calculation))
    Setting(SettingId.LOCATION) {
        SettingsRow(
            title = stringResource(Res.string.reminders_location),
            summary = locationSummary(settings),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
            onClick = { open(PrayerSheet.LOCATION) },
        )
    }
    Setting(SettingId.METHOD) {
        SettingsRow(
            title = stringResource(Res.string.reminders_method),
            summary = methodSummary(settings),
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 4),
            onClick = { open(PrayerSheet.METHOD) },
        )
    }
    Setting(SettingId.HANAFI) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_hanafi),
            summary = stringResource(Res.string.reminders_hanafi_hint),
            checked = settings.hanafi,
            onCheckedChange = { Reminders.save(settings.copy(hanafi = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 4),
        )
    }
    Setting(SettingId.ADJUST) {
        SettingsRow(
            title = stringResource(Res.string.reminders_adjust),
            summary = adjustmentSummary(settings, prayers),
            shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
            onClick = { open(PrayerSheet.ADJUST) },
        )
    }
    SettingsNote(Res.string.reminders_estimate)
}

/** The iqama of each prayer, and where the app shows it. Its reminder sits with the other prayer alerts. */
@Composable
internal fun IqamaSettings(
    settings: ReminderSettings,
    open: (PrayerSheet) -> Unit,
) {
    SettingsCategory(stringResource(Res.string.reminders_iqama_times))
    Setting(SettingId.IQAMA_TIMES) {
        SettingsRow(
            title = stringResource(Res.string.reminders_iqama_times),
            summary =
                stringResource(
                    Res.string.reminders_iqama_summary,
                    settings.iqama.joinToString("، ") { it.displayNumber() },
                ),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
            onClick = { open(PrayerSheet.IQAMA) },
        )
    }
    Setting(SettingId.SHOW_IQAMA) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_show_iqama),
            summary = stringResource(Res.string.reminders_show_iqama_hint),
            checked = settings.showIqama,
            onCheckedChange = { Reminders.save(settings.copy(showIqama = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
        )
    }
    Setting(SettingId.IQAMA_COUNTDOWN) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_iqama_countdown),
            summary = stringResource(Res.string.reminders_iqama_countdown_hint),
            checked = settings.iqamaCountdown,
            onCheckedChange = { Reminders.save(settings.copy(iqamaCountdown = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
        )
    }
}

@Composable
private fun locationSummary(settings: ReminderSettings): String {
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

@Composable
internal fun DisplaySettings(settings: ReminderSettings) {
    SettingsCategory(stringResource(Res.string.reminders_display))
    Setting(SettingId.ELAPSED) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_elapsed),
            summary = stringResource(Res.string.reminders_elapsed_hint),
            checked = settings.showElapsed,
            onCheckedChange = { Reminders.save(settings.copy(showElapsed = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
        )
    }
    Unfolding(settings.showElapsed, spacing = ListItemDefaults.SegmentedGap) {
        SegmentedListItem(
            shapes = ListItemDefaults.shapes(),
            colors = settingsItemColors(),
            verticalAlignment = Alignment.CenterVertically,
            trailingContent = {
                Choice(settings.elapsedMinutes, elapsedChoices, {
                    stringResource(Res.string.reminders_minutes, it.displayNumber())
                }) { Reminders.save(settings.copy(elapsedMinutes = it)) }
            },
        ) {
            Text(stringResource(Res.string.reminders_elapsed_duration))
        }
    }
    Setting(SettingId.JUMUAH) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_jumuah),
            summary = stringResource(Res.string.reminders_jumuah_hint),
            checked = settings.jumuah,
            onCheckedChange = { Reminders.save(settings.copy(jumuah = it)) },
        )
    }
    Setting(SettingId.SECONDS) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_seconds),
            summary = stringResource(Res.string.reminders_seconds_hint),
            checked = settings.seconds,
            onCheckedChange = { Reminders.save(settings.copy(seconds = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
        )
    }
}
