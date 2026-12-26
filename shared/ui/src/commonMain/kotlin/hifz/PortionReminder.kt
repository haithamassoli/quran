package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.clockLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.alert_prayers
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder_after
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder_when
import com.haithamassoli.aywabayan.ui.resources.reminders_permission
import com.haithamassoli.aywabayan.ui.resources.reminders_permission_hint
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The reminder for the portion, beside the plan it reminds of and among the other reminders ([WirdReminderRows] has the
 * same parameters). Its sound is that of the adhkar.
 */
@Composable
internal fun PortionReminderRows(
    icon: DrawableResource? = null,
    asksAccess: Boolean = true,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    Column {
        SettingsSwitchRow(
            stringResource(Res.string.hifz_reminder),
            stringResource(Res.string.hifz_reminder_hint),
            settings.portion,
            { Reminders.save(settings.copy(portion = it)) },
            icon = icon,
        )
        ReminderTimeRows(
            settings.portion,
            settings.portionPrayer,
            settings.portionMinute,
            asksAccess,
            indented = icon != null,
        ) { prayer, minute ->
            Reminders.save(settings.copy(portionPrayer = prayer, portionMinute = minute))
        }
    }
}

/**
 * When a reminder comes and, with [asksAccess], the way to allow it where the system blocks it. Unfolds under its
 * switch.
 */
@Composable
internal fun ReminderTimeRows(
    on: Boolean,
    prayer: Int?,
    minute: Int,
    asksAccess: Boolean,
    indented: Boolean,
    change: (prayer: Int?, minute: Int) -> Unit,
) {
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    Unfolding(on) {
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            WhenRow(prayer, minute, indented, change)
            if (asksAccess && !allowed) {
                SettingsRow(
                    stringResource(Res.string.reminders_permission),
                    ListItemDefaults.shapes(),
                    Reminders::requestPermission,
                    stringResource(Res.string.reminders_permission_hint),
                )
            }
        }
    }
}

/** One list for both ways of saying when: after a prayer first, as most portions follow one, then the clock. */
@Composable
private fun WhenRow(
    prayer: Int?,
    minute: Int,
    indented: Boolean,
    change: (prayer: Int?, minute: Int) -> Unit,
) {
    val prayers = stringArrayResource(Res.array.alert_prayers)
    val am = stringResource(Res.string.bookmark_time_am)
    val pm = stringResource(Res.string.bookmark_time_pm)
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        // Under a switch that has an icon, its words begin where those of the switch do.
        leadingContent = if (indented) ({ Spacer(Modifier.size(24.dp)) }) else null,
        trailingContent = {
            Choice(
                PortionTime(prayer, minute.takeIf { prayer == null }),
                portionTimes,
                { time ->
                    val at = time.minute
                    if (at == null) {
                        stringResource(Res.string.hifz_reminder_after, prayers.getOrElse(time.prayer ?: 0) { "" })
                    } else {
                        LocalTime(at / MINUTES, at % MINUTES).clockLabel(am, pm)
                    }
                },
            ) { time -> change(time.prayer, time.minute ?: minute) }
        },
    ) { Text(stringResource(Res.string.hifz_reminder_when)) }
}

/** After a prayer or at a minute of the day: one of the two. */
private data class PortionTime(
    val prayer: Int?,
    val minute: Int?,
)

private const val MINUTES = 60
private const val HALF_HOUR = 30
private const val PRAYERS = 5
private const val FIRST_HOUR = 4
private const val LAST_HOUR = 23

private val portionTimes =
    List(PRAYERS) { PortionTime(it, null) } +
        (FIRST_HOUR * MINUTES..LAST_HOUR * MINUTES step HALF_HOUR).map { PortionTime(null, it) }

/**
 * Tells the reminder which days the plan has and whether today's portion is done, while the app is open: the record
 * cannot change otherwise. Nothing is planned again when the answer is the same, or when the reminder is off.
 */
@Composable
internal fun PortionReminderEffect() {
    val hifz = koinInject<HifzRepository>()
    val logger = koinInject<Logger>()
    LaunchedEffect(hifz) {
        combine(hifz.record, Reminders.settings) { record, settings -> settings.knowing(record) to settings }
            .catch { e -> logger.w(e) { "Could not read the portion for its reminder" } }
            .collect { (known, settings) -> if (settings.portion && known != settings) Reminders.save(known) }
    }
}

internal fun ReminderSettings.knowing(record: HifzRecord): ReminderSettings {
    val day = record.day?.takeIf { portion -> portion.items.isNotEmpty() && portion.items.all { it.done } }
    val plan = record.plan
    return copy(
        portionDays = if (record.started && !plan.paused) plan.weekdays.toSet() else emptySet(),
        portionDoneDay = day?.day,
    )
}
