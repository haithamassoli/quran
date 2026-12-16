package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.DEFAULT_IQAMA
import com.haithamassoli.aywabayan.ui.reminders.MAX_ADJUSTMENT
import com.haithamassoli.aywabayan.ui.reminders.MAX_IQAMA
import com.haithamassoli.aywabayan.ui.reminders.NO_ADJUSTMENTS
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.todayTimes
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust
import com.haithamassoli.aywabayan.ui.resources.reminders_adjust_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_decrease
import com.haithamassoli.aywabayan.ui.resources.reminders_increase
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_times
import com.haithamassoli.aywabayan.ui.resources.reminders_minutes
import com.haithamassoli.aywabayan.ui.resources.reminders_reset
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Minutes per prayer: the reader's correction to each calculated time ([iqama] false), or the wait from each adhan to
 * its iqama. Each row shows the time it gives, so the reader matches it against the mosque's calendar.
 */
@Composable
internal fun MinutesSheet(
    settings: ReminderSettings,
    iqama: Boolean,
    close: () -> Unit,
) {
    // Only the list this sheet edits: a position found while it is open stays when it saves.
    var values by remember { mutableStateOf(if (iqama) settings.iqama else settings.adjustments) }

    fun ReminderSettings.edited() = if (iqama) copy(iqama = values) else copy(adjustments = values)
    val finish = {
        val latest = Reminders.settings.value
        val edited = latest.edited()
        if (edited != latest) Reminders.save(edited)
        close()
    }
    val defaults = if (iqama) DEFAULT_IQAMA else NO_ADJUSTMENTS
    val draft = settings.edited()
    val prayers = remember(draft) { todayTimes(draft, Clock.System.now().toEpochMilliseconds()) }

    fun set(
        index: Int,
        value: Int,
    ) {
        values = values.toMutableList().also { it[index] = value }
    }
    SettingsSheet(
        title = if (iqama) Res.string.reminders_iqama_times else Res.string.reminders_adjust,
        close = finish,
        action = {
            TextButton(
                onClick = { values = defaults },
                enabled = values != defaults,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(Res.string.reminders_reset))
            }
        },
    ) {
        Text(
            stringResource(if (iqama) Res.string.reminders_iqama_hint else Res.string.reminders_adjust_hint),
            Modifier.padding(start = 4.dp, bottom = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        // Five rows and the button do not fit a phone held sideways or very large text: the rows scroll.
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            prayers.forEachIndexed { index, prayer ->
                MinutesRow(prayer, values[index], iqama, ListItemDefaults.segmentedShapes(index, prayers.size)) {
                    set(index, it)
                }
            }
        }
        DoneButton(finish)
    }
}

/** A corrected time shows in the accent, as does every iqama: both are the reader's own. */
@Composable
private fun MinutesRow(
    prayer: PrayerTime,
    value: Int,
    iqama: Boolean,
    shapes: ListItemShapes,
    update: (Int) -> Unit,
) {
    val range = if (iqama) 0..MAX_IQAMA else -MAX_ADJUSTMENT..MAX_ADJUSTMENT
    SegmentedListItem(
        shapes = shapes,
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        supportingContent = {
            Text(
                if (iqama) prayer.iqamaTime else prayer.time,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color =
                    if (iqama ||
                        value != 0
                    ) {
                        AyWaBayanThemeTokens.colors.tint
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
            )
        },
        trailingContent = {
            Stepper(
                label = if (iqama) minutesLabel(value) else signed(value),
                decrease = stringResource(Res.string.reminders_decrease, prayer.name),
                increase = stringResource(Res.string.reminders_increase, prayer.name),
                canDecrease = value > range.first,
                canIncrease = value < range.last,
                onDecrease = { update(value - 1) },
                onIncrease = { update(value + 1) },
            )
        },
    ) {
        Text(prayer.name)
    }
}

@Composable
private fun minutesLabel(minutes: Int) =
    stringResource(Res.string.reminders_minutes, minutes.toString().displayDigits())
