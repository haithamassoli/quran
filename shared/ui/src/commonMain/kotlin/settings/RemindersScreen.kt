package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderDay
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reminders_add_widgets
import com.haithamassoli.aywabayan.ui.resources.reminders_counter
import com.haithamassoli.aywabayan.ui.resources.reminders_counter_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_widget
import com.haithamassoli.aywabayan.ui.resources.reminders_dua
import com.haithamassoli.aywabayan.ui.resources.reminders_exact
import com.haithamassoli.aywabayan.ui.resources.reminders_exact_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_ios_refresh
import com.haithamassoli.aywabayan.ui.resources.reminders_next
import com.haithamassoli.aywabayan.ui.resources.reminders_permission
import com.haithamassoli.aywabayan.ui.resources.reminders_permission_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_title
import com.haithamassoli.aywabayan.ui.resources.reminders_today
import com.haithamassoli.aywabayan.ui.resources.reminders_tomorrow
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets_android
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets_ios
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private enum class Section(
    val title: StringResource,
) {
    PRAYER(Res.string.reminders_prayer),
    DHIKR(Res.string.reminders_dhikr),
    WIDGETS(Res.string.reminders_widgets),
}

/** The selected city sets the clock for all three sections, even when notifications are off. */
@Composable
internal fun RemindersScreen(onBack: () -> Unit) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(Section.PRAYER.ordinal) }
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    val days =
        remember(now, settings.city, settings.method, settings.hanafi) {
            Reminders.days(now, 2)
        }
    val today = days.first()
    val tomorrow = days.last()
    val next = today.prayers.firstOrNull { it.atMillis > now } ?: tomorrow.prayers.first()

    // Wake only on the next prayer or midnight. Resuming after either boundary must also refresh the card.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val boundary = minOf(next.atMillis, tomorrow.startMillis)
    LaunchedEffect(lifecycle, boundary) {
        if (lifecycle == Lifecycle.State.RESUMED) {
            delay(boundary - Clock.System.now().toEpochMilliseconds())
            now = Clock.System.now().toEpochMilliseconds()
        }
    }

    SettingsPage(stringResource(Res.string.reminders_title), onBack) {
        PrayerCard(settings, today, next)
        ConnectedChoices(
            labels = Section.entries.map { stringResource(it.title) },
            selectedIndex = selected,
            onSelect = { selected = it },
            modifier = Modifier.padding(top = 12.dp),
        )
        val section = Section.entries[selected]
        if (section != Section.WIDGETS && settings.enabled) PermissionStatus()
        when (section) {
            Section.PRAYER -> {
                PrayerSettings(settings, today.prayers)
            }

            Section.DHIKR -> {
                DhikrSettings(settings)
            }

            Section.WIDGETS -> {
                WidgetPermissions(settings)
                WidgetGuide(today)
            }
        }
    }
}

@Composable
private fun PrayerCard(
    settings: ReminderSettings,
    today: ReminderDay,
    next: PrayerTime,
) {
    val colors = AyWaBayanThemeTokens.colors
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.secondaryGroupedBackground) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp).semantics(mergeDescendants = true) {}) {
                    Text(stringResource(Res.string.reminders_next), style = type.labelLarge, color = scheme.primary)
                    val name =
                        if (next in today.prayers) {
                            next.name
                        } else {
                            stringResource(Res.string.reminders_tomorrow, next.name)
                        }
                    Text("$name  ${next.time.withArabicIndicDigits()}", style = type.titleLargeEmphasized)
                }
                Choice(settings.city, Reminders.cities.keys, { stringResource(Reminders.cities.getValue(it)) }) {
                    Reminders.save(settings.copy(city = it))
                }
            }
            val title = stringResource(Res.string.reminders_today, today.city)
            FlowRow(
                Modifier.fillMaxWidth().semantics { contentDescription = title },
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                for (prayer in today.prayers) {
                    val upcoming = prayer == next
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (upcoming) scheme.primaryContainer else colors.secondaryGroupedBackground,
                        contentColor = if (upcoming) scheme.onPrimaryContainer else scheme.onSurface,
                    ) {
                        Column(
                            Modifier.padding(6.dp).semantics(mergeDescendants = true) {},
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(prayer.name, style = type.labelLarge)
                            Text(prayer.time.withArabicIndicDigits(), style = type.titleSmallEmphasized)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatus() {
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    val exact by Reminders.exactAllowed.collectAsStateWithLifecycle()
    val shape = ListItemDefaults.segmentedShapes(index = 0, count = 1)
    when {
        !allowed -> {
            SettingsRow(
                title = stringResource(Res.string.reminders_permission),
                summary = stringResource(Res.string.reminders_permission_hint),
                shapes = shape,
                onClick = Reminders::requestPermission,
            )
        }

        Reminders.isIos -> {
            SettingsNote(Res.string.reminders_ios_refresh)
        }

        !exact -> {
            SettingsRow(
                title = stringResource(Res.string.reminders_exact),
                summary = stringResource(Res.string.reminders_exact_hint),
                shapes = shape,
                onClick = Reminders::requestExactAlarms,
            )
        }
    }
}

@Composable
internal fun SettingsNote(label: StringResource) {
    Text(
        stringResource(label),
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
    )
}

@Composable
private fun WidgetGuide(today: ReminderDay) {
    SettingsCategory(stringResource(Res.string.reminders_add_widgets))
    val steps = if (Reminders.isIos) Res.string.reminders_widgets_ios else Res.string.reminders_widgets_android
    Text(stringResource(steps), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    val examples =
        listOf(
            Res.string.reminders_dhikr_widget to today.dhikr,
            Res.string.reminders_dua to today.dua,
            Res.string.reminders_counter to stringResource(Res.string.reminders_counter_hint),
        )
    examples.forEachIndexed { index, (title, text) ->
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(index, examples.size),
            colors = settingsItemColors(),
            supportingContent = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        ) {
            Text(stringResource(title), color = MaterialTheme.colorScheme.primary)
        }
    }
}
