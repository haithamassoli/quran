package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.HifzViewModel
import com.haithamassoli.aywabayan.ui.hifz.PortionReminderRows
import com.haithamassoli.aywabayan.ui.navigation.HifzRoute
import com.haithamassoli.aywabayan.ui.navigation.RemindersRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.WirdRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.alert_prayers
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_pages_map
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.reminders_all
import com.haithamassoli.aywabayan.ui.resources.reminders_none
import com.haithamassoli.aywabayan.ui.resources.reminders_short_after_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_short_evening
import com.haithamassoli.aywabayan.ui.resources.reminders_short_friday
import com.haithamassoli.aywabayan.ui.resources.reminders_short_morning
import com.haithamassoli.aywabayan.ui.resources.reminders_short_night
import com.haithamassoli.aywabayan.ui.resources.reminders_short_through_day
import com.haithamassoli.aywabayan.ui.resources.settings_hifz_start
import com.haithamassoli.aywabayan.ui.resources.settings_wird_start
import com.haithamassoli.aywabayan.ui.resources.wird_reminder
import com.haithamassoli.aywabayan.ui.wird.WirdReminderRows
import com.haithamassoli.aywabayan.ui.wird.WirdViewModel
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** What there is to be notified of, each with how it stands now. */
@Composable
internal fun Alerts(
    settings: ReminderSettings,
    doors: SettingsDoors,
) {
    HifzGroup {
        SettingsRow(
            title = stringResource(RemindersPage.PRAYER.title),
            summary = prayerSummary(settings),
            shapes = ListItemDefaults.shapes(),
            icon = Res.drawable.ic_moon,
            onClick = { doors.open(RemindersRoute(page = RemindersPage.PRAYER.name)) },
        )
        SettingsRow(
            title = stringResource(RemindersPage.DHIKR.title),
            summary = dhikrSummary(settings),
            shapes = ListItemDefaults.shapes(),
            icon = Res.drawable.ic_star,
            onClick = { doors.open(RemindersRoute(page = RemindersPage.DHIKR.name)) },
        )
        PlanReminders(settings, doors.open)
    }
}

/**
 * The reminders of «وردي» and of the portion of «حفظي». One without anything to remind of is a row that leads to where it
 * begins: its switch would promise a notification that never comes.
 */
@Composable
private fun PlanReminders(
    settings: ReminderSettings,
    open: (Route) -> Unit,
    wirds: WirdViewModel = koinViewModel(),
    hifz: HifzViewModel = koinViewModel(),
) {
    val wird by wirds.state.collectAsStateWithLifecycle()
    val now by hifz.state.collectAsStateWithLifecycle()
    Setting(SettingId.WIRD_REMINDER) {
        if (wird?.current?.isEmpty() == true && !settings.wird) {
            SettingsRow(
                title = stringResource(Res.string.wird_reminder),
                summary = stringResource(Res.string.settings_wird_start),
                shapes = ListItemDefaults.shapes(),
                icon = Res.drawable.ic_menu_book,
                onClick = { open(WirdRoute()) },
            )
        } else {
            WirdReminderRows(wird?.current.orEmpty(), Res.drawable.ic_menu_book, asksAccess = false)
        }
    }
    Setting(SettingId.PORTION_REMINDER) {
        if (now?.record?.started == false && !settings.portion) {
            SettingsRow(
                title = stringResource(Res.string.hifz_reminder),
                summary = stringResource(Res.string.settings_hifz_start),
                shapes = ListItemDefaults.shapes(),
                icon = Res.drawable.ic_pages_map,
                onClick = { open(HifzRoute()) },
            )
        } else {
            PortionReminderRows(Res.drawable.ic_pages_map, asksAccess = false)
        }
    }
}

/** «الفجر، العشاء», «الصلوات الخمس» or «متوقفة». */
@Composable
private fun prayerSummary(settings: ReminderSettings): String {
    val names = stringArrayResource(Res.array.alert_prayers)
    return when (settings.prayers.size) {
        0 -> {
            stringResource(Res.string.reminders_none)
        }

        names.size -> {
            stringResource(Res.string.reminders_all)
        }

        else -> {
            settings.prayers
                .sorted()
                .mapNotNull(names::getOrNull)
                .joinToString("، ")
        }
    }
}

/** «الصباح، المساء، النوم», or «متوقفة». */
@Composable
private fun dhikrSummary(settings: ReminderSettings): String =
    listOf(
        settings.morning to Res.string.reminders_short_morning,
        settings.evening to Res.string.reminders_short_evening,
        settings.afterPrayer to Res.string.reminders_short_after_prayer,
        (settings.dailyCount > 0) to Res.string.reminders_short_through_day,
        settings.night to Res.string.reminders_short_night,
        settings.friday to Res.string.reminders_short_friday,
    ).filter { it.first }
        .map { stringResource(it.second) }
        .ifEmpty { listOf(stringResource(Res.string.reminders_none)) }
        .joinToString("، ")
