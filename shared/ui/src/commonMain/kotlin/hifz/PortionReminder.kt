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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.reminders.ReminderTime
import com.haithamassoli.aywabayan.core.reminders.knowing
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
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
import com.haithamassoli.aywabayan.ui.resources.wird_reminder_together
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    ReminderRows(
        stringResource(Res.string.hifz_reminder),
        stringResource(Res.string.hifz_reminder_hint),
        settings.portion,
        icon,
        asksAccess,
        { Reminders.save(settings.copy(portion = it)) },
    ) {
        val at = settings.run { ReminderTime(portionPrayer, if (portionPrayer == null) portionMinute else 0) }
        TimeRow(stringResource(Res.string.hifz_reminder_when), at, reminderTimes, indented = icon != null) {
            Reminders.save(
                settings.copy(
                    portionPrayer = it.prayer,
                    portionMinute = if (it.prayer == null) it.minute else settings.portionMinute,
                ),
            )
        }
    }
}

/**
 * The switch of a reminder, which unfolds its [times] and, with [asksAccess], the way to allow it where the system
 * blocks it.
 */
@Composable
internal fun ReminderRows(
    title: String,
    hint: String,
    on: Boolean,
    icon: DrawableResource?,
    asksAccess: Boolean,
    turn: (Boolean) -> Unit,
    times: @Composable () -> Unit,
) {
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    Column {
        SettingsSwitchRow(title, hint, on, turn, icon = icon)
        Unfolding(on, spacing = ListItemDefaults.SegmentedGap) {
            times()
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

/** When [label] comes: one list for both ways of saying it, or for whatever [times] has. */
@Composable
internal fun <T : ReminderTime?> TimeRow(
    label: String,
    at: T,
    times: List<T>,
    indented: Boolean,
    change: (T) -> Unit,
) {
    val choice = @Composable {
        Choice(at, times, { it?.label() ?: stringResource(Res.string.wird_reminder_together) }, change)
    }
    // Beside a time in large text the label would be left the width of one letter.
    val below = LocalDensity.current.fontScale > MOST_BESIDE
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        // Under a switch that has an icon, its words begin where those of the switch do.
        leadingContent = if (indented) ({ Spacer(Modifier.size(24.dp)) }) else null,
        trailingContent = choice.takeUnless { below },
        supportingContent = choice.takeIf { below },
    ) { Text(label) }
}

/** «بعد العشاء بنصف ساعة», «٩:٠٠ م». */
@Composable
internal fun ReminderTime.label(): String {
    val after = prayer
    return if (after == null) {
        LocalTime(minute / MINUTES, minute % MINUTES)
            .clockLabel(stringResource(Res.string.bookmark_time_am), stringResource(Res.string.bookmark_time_pm))
    } else {
        stringResource(
            Res.string.hifz_reminder_after,
            stringArrayResource(Res.array.alert_prayers).getOrElse(after) { "" },
        )
    }
}

/** The text scale up to which a narrow phone has room for a label and its time on one line. */
private const val MOST_BESIDE = 1.2f

private const val MINUTES = 60
private const val HALF_HOUR = 30
private const val PRAYERS = 5
private const val FIRST_HOUR = 4
private const val LAST_HOUR = 23

/** After a prayer first, as most portions follow one, then the clock. */
internal val reminderTimes: List<ReminderTime> =
    List(PRAYERS) { ReminderTime(it) } +
        (FIRST_HOUR * MINUTES..LAST_HOUR * MINUTES step HALF_HOUR).map { ReminderTime(null, it) }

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
