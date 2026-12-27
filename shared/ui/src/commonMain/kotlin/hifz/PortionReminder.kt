package com.haithamassoli.aywabayan.ui.hifz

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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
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
    ReminderRows(
        Res.string.hifz_reminder,
        Res.string.hifz_reminder_hint,
        settings.run { PlanReminder(portion, portionPrayer, portionMinute) },
        icon,
        asksAccess,
    ) { Reminders.save(settings.copy(portion = it.on, portionPrayer = it.prayer, portionMinute = it.minute)) }
}

/** Whether a plan reminds of itself, and when: after [prayer], or at the [minute] of the day without one. */
internal data class PlanReminder(
    val on: Boolean,
    val prayer: Int?,
    val minute: Int,
)

/**
 * The switch of [reminder], which unfolds when it comes and, with [asksAccess], the way to allow it where the system
 * blocks it.
 */
@Composable
internal fun ReminderRows(
    title: StringResource,
    hint: StringResource,
    reminder: PlanReminder,
    icon: DrawableResource?,
    asksAccess: Boolean,
    change: (PlanReminder) -> Unit,
) {
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    Column {
        SettingsSwitchRow(
            stringResource(title),
            stringResource(hint),
            reminder.on,
            { change(reminder.copy(on = it)) },
            icon = icon,
        )
        Unfolding(reminder.on, spacing = ListItemDefaults.SegmentedGap) {
            WhenRow(reminder, indented = icon != null, change)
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
    reminder: PlanReminder,
    indented: Boolean,
    change: (PlanReminder) -> Unit,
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
                PortionTime(reminder.prayer, reminder.minute.takeIf { reminder.prayer == null }),
                portionTimes,
                { time ->
                    val at = time.minute
                    if (at == null) {
                        stringResource(Res.string.hifz_reminder_after, prayers.getOrElse(time.prayer ?: 0) { "" })
                    } else {
                        LocalTime(at / MINUTES, at % MINUTES).clockLabel(am, pm)
                    }
                },
            ) { time -> change(reminder.copy(prayer = time.prayer, minute = time.minute ?: reminder.minute)) }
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

/** Keeps the reminder in step with the record while the app is open, as the record cannot change otherwise. */
@Composable
internal fun PortionReminderEffect() {
    val hifz = koinInject<HifzRepository>()
    val logger = koinInject<Logger>()
    LaunchedEffect(hifz) { tellPortionReminder(hifz, logger) }
}

/**
 * Tells the reminder which days the plan has and whether today's portion is done. Nothing is planned again when the
 * answer is the same.
 *
 * The record is read only while the reminder is on, and turning it on begins with that: what it was told last may be of
 * another plan, or of none.
 */
internal suspend fun tellPortionReminder(
    hifz: HifzRepository,
    logger: Logger,
) = Reminders.settings.map { it.portion }.distinctUntilChanged().collectLatest { on ->
    if (!on) return@collectLatest
    combine(hifz.record, Reminders.settings) { record, settings -> settings.knowing(record) to settings }
        .catch { e -> logger.w(e) { "Could not read the portion for its reminder" } }
        .collect { (known, settings) -> if (settings.portion && known != settings) Reminders.save(known) }
}

internal fun ReminderSettings.knowing(record: HifzRecord): ReminderSettings {
    val day = record.day?.takeIf { portion -> portion.items.isNotEmpty() && portion.items.all { it.done } }
    val plan = record.plan
    return copy(
        portionDays = if (record.started && !plan.paused) plan.weekdays.toSet() else emptySet(),
        portionDoneDay = day?.day,
    )
}
