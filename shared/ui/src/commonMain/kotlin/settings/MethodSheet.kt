package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.reminders.ANGLE_STEP
import com.haithamassoli.aywabayan.ui.reminders.AUTO_METHOD
import com.haithamassoli.aywabayan.ui.reminders.CUSTOM_METHOD
import com.haithamassoli.aywabayan.ui.reminders.MAX_ANGLE
import com.haithamassoli.aywabayan.ui.reminders.MIN_ANGLE
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.method
import com.haithamassoli.aywabayan.ui.reminders.methodKeys
import com.haithamassoli.aywabayan.ui.reminders.methodName
import com.haithamassoli.aywabayan.ui.reminders.prayerMethods
import com.haithamassoli.aywabayan.ui.reminders.todayTimes
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.method_auto_region
import com.haithamassoli.aywabayan.ui.resources.method_auto_summary
import com.haithamassoli.aywabayan.ui.resources.method_custom_region
import com.haithamassoli.aywabayan.ui.resources.reminders_decrease_angle
import com.haithamassoli.aywabayan.ui.resources.reminders_degrees
import com.haithamassoli.aywabayan.ui.resources.reminders_fajr_angle
import com.haithamassoli.aywabayan.ui.resources.reminders_increase_angle
import com.haithamassoli.aywabayan.ui.resources.reminders_isha_angle
import com.haithamassoli.aywabayan.ui.resources.reminders_method
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Every method with the region that publishes it, under a preview of today's times as the chosen one places them;
 * «مخصص» unfolds its two angles.
 */
@Composable
internal fun MethodSheet(
    settings: ReminderSettings,
    close: () -> Unit,
) {
    // Only the fields this sheet edits: a position found while it is open stays when it saves. Saveable, as in
    // [MinutesSheet].
    var method by rememberSaveable { mutableStateOf(settings.method) }
    var fajr by rememberSaveable { mutableStateOf(settings.customFajr) }
    var isha by rememberSaveable { mutableStateOf(settings.customIsha) }
    val draft = settings.copy(method = method, customFajr = fajr, customIsha = isha)
    val finish = {
        val latest = Reminders.settings.value
        val edited = latest.copy(method = method, customFajr = fajr, customIsha = isha)
        if (edited != latest) Reminders.save(edited)
        close()
    }
    val preview = remember(draft) { todayTimes(draft, Clock.System.now().toEpochMilliseconds()) }
    SettingsSheet(Res.string.reminders_method, finish) {
        TimesPreview(preview)
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            methodKeys.forEachIndexed { index, key ->
                val chosen = draft.method == key
                SegmentedListItem(
                    selected = chosen,
                    onClick = { method = key },
                    shapes = ListItemDefaults.segmentedShapes(index, methodKeys.size),
                    colors = settingsItemColors(),
                    supportingContent = { Text(methodRegion(key, draft)) },
                    verticalAlignment = Alignment.CenterVertically,
                    trailingContent = { MenuCheck(chosen) },
                ) {
                    Text(stringResource(methodName(key)).displayDigits())
                }
                if (key == CUSTOM_METHOD) {
                    Unfolding(chosen, spacing = ListItemDefaults.SegmentedGap) {
                        AngleRow(Res.string.reminders_fajr_angle, fajr) { fajr = it }
                        AngleRow(Res.string.reminders_isha_angle, isha) { isha = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun methodRegion(
    key: String,
    settings: ReminderSettings,
): String =
    when (key) {
        AUTO_METHOD -> {
            val auto = settings.copy(method = AUTO_METHOD).method()
            stringResource(Res.string.method_auto_region, stringResource(auto.name))
        }

        CUSTOM_METHOD -> {
            stringResource(Res.string.method_custom_region, decimal(settings.customFajr), decimal(settings.customIsha))
        }

        else -> {
            stringResource(prayerMethods.getValue(key).region ?: methodName(key))
        }
    }.displayDigits()

/** «تلقائي: …» names the method it resolved to; «مخصص» its angles. */
@Composable
internal fun methodSummary(settings: ReminderSettings): String =
    when (settings.method) {
        AUTO_METHOD -> stringResource(Res.string.method_auto_summary, stringResource(settings.method().name))
        CUSTOM_METHOD -> stringResource(methodName(CUSTOM_METHOD)) + ": " + methodRegion(CUSTOM_METHOD, settings)
        else -> stringResource(methodName(settings.method))
    }.displayDigits()

@Composable
private fun AngleRow(
    title: StringResource,
    value: Double,
    update: (Double) -> Unit,
) {
    val name = stringResource(title)
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            Stepper(
                label = stringResource(Res.string.reminders_degrees, decimal(value)),
                decrease = stringResource(Res.string.reminders_decrease_angle, name),
                increase = stringResource(Res.string.reminders_increase_angle, name),
                canDecrease = value > MIN_ANGLE,
                canIncrease = value < MAX_ANGLE,
                onDecrease = { update(value - ANGLE_STEP) },
                onIncrease = { update(value + ANGLE_STEP) },
            )
        },
    ) {
        Text(name)
    }
}

/** Today's five times as the draft places them, in the accent's container above the choices. */
@Composable
private fun TimesPreview(prayers: List<PrayerTime>) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp)) {
            for (prayer in prayers) {
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(prayer.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    Text(
                        clockOnly(prayer.time),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** «١٢:٣٢» without «م»: five columns of a phone have no room for it, and the order of the day says which half. */
private fun clockOnly(label: String) = label.substringBefore(' ')
