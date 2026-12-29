package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.UnavailableSwitchRow
import com.haithamassoli.aywabayan.ui.reminders.ActivityAccess
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.activities_denied
import com.haithamassoli.aywabayan.ui.resources.activities_denied_hint
import com.haithamassoli.aywabayan.ui.resources.activities_prayer
import com.haithamassoli.aywabayan.ui.resources.activities_prayer_hint
import com.haithamassoli.aywabayan.ui.resources.activities_prayer_unsupported
import com.haithamassoli.aywabayan.ui.resources.activities_tasbih
import com.haithamassoli.aywabayan.ui.resources.activities_tasbih_hint
import com.haithamassoli.aywabayan.ui.resources.activities_tasbih_running
import com.haithamassoli.aywabayan.ui.resources.activities_title
import org.jetbrains.compose.resources.stringResource

/** The system shows an activity only outside the app, so the rows have to say that it is there. */
@Composable
internal fun LiveActivitySettings(settings: ReminderSettings) {
    val access by Reminders.activities.access.collectAsStateWithLifecycle()
    val tasbih by Reminders.activities.tasbih.collectAsStateWithLifecycle()
    if (access == ActivityAccess.UNSUPPORTED) return
    SettingsCategory(stringResource(Res.string.activities_title))
    if (access == ActivityAccess.DENIED) {
        SettingsRow(
            title = stringResource(Res.string.activities_denied),
            summary = stringResource(Res.string.activities_denied_hint),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
            onClick = Reminders::openBackgroundSettings,
        )
        return
    }
    val first = ListItemDefaults.segmentedShapes(index = 0, count = 2)
    if (access == ActivityAccess.SCHEDULED) {
        SettingsSwitchRow(
            title = stringResource(Res.string.activities_prayer),
            summary = stringResource(Res.string.activities_prayer_hint),
            checked = settings.livePrayer,
            onCheckedChange = { Reminders.save(settings.copy(livePrayer = it)) },
            shapes = first,
        )
    } else {
        UnavailableSwitchRow(
            title = stringResource(Res.string.activities_prayer),
            reason = stringResource(Res.string.activities_prayer_unsupported).displayDigits(),
            shapes = first,
        )
    }
    val hint = if (tasbih) Res.string.activities_tasbih_running else Res.string.activities_tasbih_hint
    SettingsSwitchRow(
        title = stringResource(Res.string.activities_tasbih),
        summary = stringResource(hint).displayDigits(),
        checked = tasbih,
        onCheckedChange = Reminders.activities::turnTasbih,
        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
    )
}
