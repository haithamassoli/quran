package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedToggles
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.UnavailableSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.reminders.AlarmAccess
import com.haithamassoli.aywabayan.ui.reminders.BY_PRAYER
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderKind
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.reminders_adhan_over_silent
import com.haithamassoli.aywabayan.ui.resources.reminders_after_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_after_prayer_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_all
import com.haithamassoli.aywabayan.ui.resources.reminders_all_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_at_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_battery
import com.haithamassoli.aywabayan.ui.resources.reminders_before
import com.haithamassoli.aywabayan.ui.resources.reminders_by_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_daily
import com.haithamassoli.aywabayan.ui.resources.reminders_default
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_focus
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_focus_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_over_silent_android
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_sound
import com.haithamassoli.aywabayan.ui.resources.reminders_dua
import com.haithamassoli.aywabayan.ui.resources.reminders_dua_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_evening
import com.haithamassoli.aywabayan.ui.resources.reminders_evening_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_frequency
import com.haithamassoli.aywabayan.ui.resources.reminders_friday
import com.haithamassoli.aywabayan.ui.resources.reminders_friday_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_alert
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_alert_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_istighfar
import com.haithamassoli.aywabayan.ui.resources.reminders_kinds
import com.haithamassoli.aywabayan.ui.resources.reminders_minutes
import com.haithamassoli.aywabayan.ui.resources.reminders_mishary
import com.haithamassoli.aywabayan.ui.resources.reminders_morning
import com.haithamassoli.aywabayan.ui.resources.reminders_morning_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_night
import com.haithamassoli.aywabayan.ui.resources.reminders_night_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_off
import com.haithamassoli.aywabayan.ui.resources.reminders_over_silent
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer_over_silent_android
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer_over_silent_denied
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer_over_silent_ios
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer_over_silent_unsupported
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer_sound
import com.haithamassoli.aywabayan.ui.resources.reminders_preview
import com.haithamassoli.aywabayan.ui.resources.reminders_qatami
import com.haithamassoli.aywabayan.ui.resources.reminders_salawat
import com.haithamassoli.aywabayan.ui.resources.reminders_silent
import com.haithamassoli.aywabayan.ui.resources.reminders_spoken
import com.haithamassoli.aywabayan.ui.resources.reminders_spoken_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_suraihi
import com.haithamassoli.aywabayan.ui.resources.reminders_tasbih
import com.haithamassoli.aywabayan.ui.resources.reminders_through_day
import com.haithamassoli.aywabayan.ui.resources.reminders_timing
import com.haithamassoli.aywabayan.ui.resources.reminders_tone
import com.haithamassoli.aywabayan.ui.resources.reminders_wasilah
import com.haithamassoli.aywabayan.ui.resources.reminders_wasilah_hint
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The alerts come first, right under the next prayer: they are what the reader comes here for, again and again. Where
 * and how the times are calculated is settled once, below them; the card above has a button for the city, and «العرض»
 * is last. Keep timing preferences when all prayers are off, so opting back in restores the reader's choices.
 */
@Composable
internal fun PrayerSettings(
    settings: ReminderSettings,
    prayers: List<PrayerTime>,
    open: (PrayerSheet) -> Unit,
) {
    SettingsCategory(stringResource(Res.string.reminders_at_prayer))
    Setting(SettingId.PRAYER_ALERTS) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_all),
            summary = stringResource(Res.string.reminders_all_hint),
            checked = settings.prayers.size == prayers.size,
            onCheckedChange = { all ->
                Reminders.save(settings.copy(prayers = if (all) prayers.indices.toSet() else emptySet()))
            },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        )
    }
    ConnectedToggles(
        labels = prayers.map { it.name },
        isSelected = { it in settings.prayers },
        onToggle = { index ->
            val selected = settings.prayers
            Reminders.save(settings.copy(prayers = if (index in selected) selected - index else selected + index))
        },
        modifier = Modifier.padding(top = 6.dp),
    )
    Unfolding(settings.prayers.isNotEmpty(), spacing = ListItemDefaults.SegmentedGap) { PrayerTiming(settings) }
    Setting(SettingId.ADHAN_SOUND) {
        SoundSetting(settings.prayerSound, ReminderKind.ADHAN) { Reminders.save(settings.copy(prayerSound = it)) }
    }
    Setting(SettingId.ADHAN_OVER_SILENT) {
        PrayerOverSilent(settings)
    }
    ScheduledAheadNote(settings)
    CalculationSettings(settings, prayers, open)
    IqamaSettings(settings, open)
    DisplaySettings(settings)
}

@Composable
private fun PrayerTiming(settings: ReminderSettings) {
    SettingsCategory(stringResource(Res.string.reminders_timing))
    Setting(SettingId.BEFORE_ADHAN) {
        MinuteSetting(Res.string.reminders_before, settings.beforeMinutes) {
            Reminders.save(settings.copy(beforeMinutes = it))
        }
    }
    Setting(SettingId.WASILAH) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_wasilah),
            summary = stringResource(Res.string.reminders_wasilah_hint),
            checked = settings.wasilah,
            onCheckedChange = { Reminders.save(settings.copy(wasilah = it)) },
        )
    }
    Setting(SettingId.IQAMA_ALERT) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_iqama_alert),
            summary = stringResource(Res.string.reminders_iqama_alert_hint),
            checked = settings.iqamaAlert,
            onCheckedChange = { Reminders.save(settings.copy(iqamaAlert = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
        )
    }
}

private const val MAX_MINUTES = 30
private const val FREQUENT_DAILY = 12
private val dailyCounts = (0..8).toList() + listOf(FREQUENT_DAILY, 16, 24, 32)
private val dailyLabels =
    mapOf(
        "tasbih" to Res.string.reminders_tasbih,
        "istighfar" to Res.string.reminders_istighfar,
        "salawat" to Res.string.reminders_salawat,
    )

@Composable
private fun MinuteSetting(
    title: StringResource,
    value: Int,
    update: (Int) -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
        colors = settingsItemColors(),
        trailingContent = {
            Choice(value, 0..MAX_MINUTES, { minutes ->
                if (minutes == 0) {
                    stringResource(Res.string.reminders_off)
                } else {
                    stringResource(Res.string.reminders_minutes, minutes.displayNumber())
                }
            }, update)
        },
    ) {
        Text(stringResource(title))
    }
}

@Composable
internal fun DhikrSettings(settings: ReminderSettings) {
    DailyDhikr(settings)
    Setting(SettingId.DHIKR_SOUND) {
        SoundSetting(settings.reminderSound, ReminderKind.DHIKR) { Reminders.save(settings.copy(reminderSound = it)) }
    }
    Setting(SettingId.DHIKR_OVER_SILENT) {
        DhikrOverSilent(settings)
    }
    Unfolding(settings.reminderSound == "spoken") { SettingsNote(Res.string.reminders_spoken_hint) }
    ScheduledAheadNote(settings)
}

@Composable
private fun DailyDhikr(settings: ReminderSettings) {
    SettingsCategory(stringResource(Res.string.reminders_daily))
    Setting(SettingId.MORNING) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_morning),
            summary = stringResource(Res.string.reminders_morning_hint),
            checked = settings.morning,
            onCheckedChange = { Reminders.save(settings.copy(morning = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
        )
    }
    Setting(SettingId.EVENING) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_evening),
            summary = stringResource(Res.string.reminders_evening_hint),
            checked = settings.evening,
            onCheckedChange = { Reminders.save(settings.copy(evening = it)) },
        )
    }
    Setting(SettingId.AFTER_PRAYER) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_after_prayer),
            summary = stringResource(Res.string.reminders_after_prayer_hint),
            checked = settings.afterPrayer,
            onCheckedChange = { Reminders.save(settings.copy(afterPrayer = it)) },
        )
    }
    Setting(SettingId.THROUGH_DAY) {
        DailyCount(settings)
    }
    Setting(SettingId.DUA) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_dua),
            summary = stringResource(Res.string.reminders_dua_hint).displayDigits(),
            checked = settings.dua,
            onCheckedChange = { Reminders.save(settings.copy(dua = it)) },
        )
    }
    Setting(SettingId.NIGHT) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_night),
            summary = stringResource(Res.string.reminders_night_hint).displayDigits(),
            checked = settings.night,
            onCheckedChange = { Reminders.save(settings.copy(night = it)) },
        )
    }
    Setting(SettingId.FRIDAY) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_friday),
            summary = stringResource(Res.string.reminders_friday_hint).displayDigits(),
            checked = settings.friday,
            onCheckedChange = { Reminders.save(settings.copy(friday = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
        )
    }
}

@Composable
private fun DailyCount(settings: ReminderSettings) {
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        supportingContent = { Text(stringResource(Res.string.reminders_frequency).displayDigits()) },
        trailingContent = {
            Choice(settings.dailyCount, dailyCounts, {
                if (it == 0) stringResource(Res.string.reminders_off) else it.displayNumber()
            }) { Reminders.save(settings.copy(dailyCount = it)) }
        },
    ) {
        Text(stringResource(Res.string.reminders_through_day))
    }
    Unfolding(settings.dailyCount > 0) { DailyKinds(settings) }
}

@Composable
private fun DailyKinds(settings: ReminderSettings) {
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        supportingContent = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    dailyLabels.forEach { (kind, label) ->
                        val selected = settings.dailyKinds
                        val checked = kind in selected
                        // Announce the final choice as checked and unavailable, with a single tap target per label.
                        Row(
                            Modifier
                                .toggleable(checked, enabled = !checked || selected.size > 1, role = Role.Checkbox) {
                                    val kinds = if (it) selected + kind else selected - kind
                                    if (kinds.isNotEmpty()) Reminders.save(settings.copy(dailyKinds = kinds))
                                }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(end = 4.dp))
                            Text(stringResource(label))
                        }
                    }
                }
                if (settings.dailyCount >= FREQUENT_DAILY) {
                    Text(
                        stringResource(Res.string.reminders_battery),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
    ) {
        Text(stringResource(Res.string.reminders_kinds))
    }
}

/** «نغمة ١» to «نغمة ٧», which the search of Settings names too. */
internal val TONES = 1..7
private val tones = TONES.map { "tone_0$it" } + listOf("default", "silent")
private val adhans = listOf("adhan_mishary", "adhan_qatami", "adhan_suraihi")
private val prayerSounds = listOf(BY_PRAYER) + adhans + tones
private val reminderSounds = listOf("spoken") + adhans + tones

@Composable
private fun soundLabel(sound: String): String =
    when (sound) {
        "spoken" -> stringResource(Res.string.reminders_spoken)
        BY_PRAYER -> stringResource(Res.string.reminders_by_prayer)
        "adhan_mishary" -> stringResource(Res.string.reminders_mishary)
        "adhan_qatami" -> stringResource(Res.string.reminders_qatami)
        "adhan_suraihi" -> stringResource(Res.string.reminders_suraihi).displayDigits()
        "silent" -> stringResource(Res.string.reminders_silent)
        "default" -> stringResource(Res.string.reminders_default)
        else -> stringResource(Res.string.reminders_tone, sound.takeLast(1).displayDigits())
    }

@Composable
private fun SoundSetting(
    selected: String,
    kind: ReminderKind,
    update: (String) -> Unit,
) {
    val prayer = kind != ReminderKind.DHIKR
    val label = if (prayer) Res.string.reminders_prayer_sound else Res.string.reminders_dhikr_sound
    SettingsCategory(stringResource(label))
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
        colors = settingsItemColors(),
        trailingContent = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = { Reminders.preview(kind) }) {
                Icon(painterResource(Res.drawable.ic_study_play), null)
                Text(stringResource(Res.string.reminders_preview), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        Choice(selected, if (prayer) prayerSounds else reminderSounds, { soundLabel(it) }, update)
    }
}

/** On iOS this needs an alarm, which only the adhan gets. The row says what the phone in hand can do. */
@Composable
private fun PrayerOverSilent(settings: ReminderSettings) {
    val access by Reminders.alarms.access.collectAsStateWithLifecycle()
    val shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2)
    if (access == AlarmAccess.UNSUPPORTED) {
        UnavailableSwitchRow(
            title = stringResource(Res.string.reminders_adhan_over_silent),
            reason = stringResource(Res.string.reminders_prayer_over_silent_unsupported).displayDigits(),
            shapes = shapes,
        )
        return
    }
    val ios = Reminders.isIos
    val summary =
        when {
            !ios -> Res.string.reminders_prayer_over_silent_android
            access == AlarmAccess.DENIED -> Res.string.reminders_prayer_over_silent_denied
            else -> Res.string.reminders_prayer_over_silent_ios
        }
    SettingsSwitchRow(
        title = stringResource(if (ios) Res.string.reminders_adhan_over_silent else Res.string.reminders_over_silent),
        summary = stringResource(summary),
        // Access can be withdrawn in system settings after the switch was turned on.
        checked = settings.prayerOverSilent && access == AlarmAccess.ALLOWED,
        onCheckedChange = Reminders.alarms::turn,
        shapes = shapes,
    )
}

/** iOS keeps notifications mute in silent mode, so the switch there only promises to pass through Focus. */
@Composable
private fun DhikrOverSilent(settings: ReminderSettings) {
    val ios = Reminders.isIos
    SettingsSwitchRow(
        title = stringResource(if (ios) Res.string.reminders_dhikr_focus else Res.string.reminders_over_silent),
        summary =
            stringResource(
                if (ios) Res.string.reminders_dhikr_focus_hint else Res.string.reminders_dhikr_over_silent_android,
            ),
        checked = settings.dhikrOverSilent,
        onCheckedChange = { Reminders.save(settings.copy(dhikrOverSilent = it)) },
        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
    )
}
