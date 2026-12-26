package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.ReminderTimeRows
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_reminder
import com.haithamassoli.aywabayan.ui.resources.wird_reminder_hint
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** The reminder where a new wird is looked at, for its first week. After that it is one of the plans' settings. */
@Composable
internal fun ReminderOffer(now: WirdShown) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    // Kept while the screen is open: turned on, it unfolds when it comes.
    val offered = rememberSaveable { !settings.wird }
    val began =
        now.record.run { reading + tafsir + khatmaDays }.minOfOrNull { it.from } ?: return
    if (offered && !now.on.paused && now.today - began < DAYS_IN_WEEK) HifzGroup { WirdReminderRows() }
}

/**
 * One reminder for all the wirds, after a prayer or at a time: rows of a group of settings.
 *
 * @param icon shown where the rows stand among reminders of other things.
 * @param asksAccess whether the row that allows notifications comes with them, where nothing else on the page does.
 */
@Composable
internal fun WirdReminderRows(
    icon: DrawableResource? = null,
    asksAccess: Boolean = true,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    Column {
        SettingsSwitchRow(
            stringResource(Res.string.wird_reminder),
            stringResource(Res.string.wird_reminder_hint),
            settings.wird,
            { Reminders.save(settings.copy(wird = it)) },
            icon = icon,
        )
        ReminderTimeRows(
            settings.wird,
            settings.wirdPrayer,
            settings.wirdMinute,
            asksAccess,
            indented = icon != null,
        ) { prayer, minute ->
            Reminders.save(settings.copy(wirdPrayer = prayer, wirdMinute = minute))
        }
    }
}
