package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.core.reminders.PrayerTime
import com.haithamassoli.aywabayan.core.reminders.ReminderDay
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.RemindersRoute
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.place
import com.haithamassoli.aywabayan.ui.reminders.prayerPlanner
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_display
import com.haithamassoli.aywabayan.ui.resources.ic_location
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import com.haithamassoli.aywabayan.ui.resources.reminders_alerts
import com.haithamassoli.aywabayan.ui.resources.reminders_blocked
import com.haithamassoli.aywabayan.ui.resources.reminders_blocked_allow
import com.haithamassoli.aywabayan.ui.resources.reminders_blocked_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr
import com.haithamassoli.aywabayan.ui.resources.reminders_exact
import com.haithamassoli.aywabayan.ui.resources.reminders_exact_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_ios_refresh
import com.haithamassoli.aywabayan.ui.resources.reminders_location
import com.haithamassoli.aywabayan.ui.resources.reminders_my_location
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_times
import com.haithamassoli.aywabayan.ui.resources.reminders_times_section
import com.haithamassoli.aywabayan.ui.resources.settings_notifications
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** The pages behind the rows of «الإشعارات والأذان» that hold more than a switch. */
internal enum class RemindersPage(
    val title: StringResource,
) {
    PRAYER(Res.string.reminders_prayer),
    DHIKR(Res.string.reminders_dhikr),
    TIMES(Res.string.reminders_times),
}

/**
 * «الإشعارات والأذان»: everything the app can notify the reader of, with how each stands now. The prayers and the adhkar
 * have pages of their own ([RemindersPageScreen]); the wird and the portion are one switch and its time, the same as
 * beside their plans. Under them the place all the times are for, and what the system allows.
 *
 * Opened from the search of Settings, it points at the [setting] found, once.
 */
@Composable
internal fun RemindersScreen(
    doors: SettingsDoors,
    setting: SettingId? = null,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    var choosingPlace by rememberSaveable { mutableStateOf(false) }
    PrayerSheetHost(PrayerSheet.LOCATION.takeIf { choosingPlace }, settings) { choosingPlace = false }
    PointingAt(setting) {
        SettingsPage(stringResource(Res.string.settings_notifications), doors.back, SINGLE_LIST_MAX_WIDTH) {
            if (settings.enabled) PermissionStatus()
            SettingsCategory(stringResource(Res.string.reminders_alerts))
            Alerts(settings, doors)
            SettingsCategory(stringResource(Res.string.reminders_times_section))
            Setting(SettingId.LOCATION) {
                SettingsRow(
                    title = stringResource(Res.string.reminders_location),
                    summary = locationSummary(settings),
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    icon = Res.drawable.ic_location,
                    onClick = { choosingPlace = true },
                )
            }
            SettingsRow(
                title = stringResource(RemindersPage.TIMES.title),
                summary = methodSummary(settings),
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                icon = Res.drawable.ic_display,
                onClick = { doors.open(RemindersRoute(page = RemindersPage.TIMES.name)) },
            )
            Setting(SettingId.PERMISSIONS) { ReminderPermissions() }
        }
    }
}

/** One [page] of «الإشعارات والأذان», pointing at the [setting] the search led to. */
@Composable
internal fun RemindersPageScreen(
    page: RemindersPage,
    onBack: () -> Unit,
    setting: SettingId? = null,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf<PrayerSheet?>(null) }
    PrayerSheetHost(sheet, settings) { sheet = null }
    PointingAt(setting?.shownWith(settings)) {
        SettingsPage(stringResource(page.title), onBack, SINGLE_LIST_MAX_WIDTH) {
            if (page != RemindersPage.TIMES && settings.enabled) PermissionStatus()
            when (page) {
                RemindersPage.PRAYER -> {
                    PrayerSettings(settings, rememberPrayerDays(settings).today.prayers)
                }

                RemindersPage.DHIKR -> {
                    DhikrSettings(settings)
                }

                RemindersPage.TIMES -> {
                    CalculationSettings(settings, rememberPrayerDays(settings).today.prayers) {
                        sheet = it
                    }
                }
            }
        }
    }
}

/** Points at the row of [setting] once, however often the screen comes back to the front. */
@Composable
internal fun PointingAt(
    setting: SettingId?,
    content: @Composable () -> Unit,
) {
    var pointed by rememberSaveable { mutableStateOf(false) }
    val reveal = remember { SettingsReveal(setting?.takeUnless { pointed }) }
    LaunchedEffect(Unit) { pointed = true }
    CompositionLocalProvider(LocalSettingsReveal provides reveal, content = content)
}

/** The times of today, and the prayer that comes next, which can be tomorrow's Fajr. */
internal class PrayerDays(
    val today: ReminderDay,
    val next: PrayerTime,
)

/** Follows the clock of the chosen place, even when notifications are off. */
@Composable
internal fun rememberPrayerDays(settings: ReminderSettings): PrayerDays {
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    val days = remember(now, settings, ReminderDigits.western) { prayerPlanner(settings).days(now, 2) }
    val (today, tomorrow) = days
    val next = today.prayers.firstOrNull { it.atMillis > now } ?: tomorrow.prayers.first()

    // Wake only on the next prayer or midnight. Resuming after either boundary must also refresh the widgets shown.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val boundary = minOf(next.atMillis, tomorrow.startMillis)
    LaunchedEffect(lifecycle, boundary) {
        if (lifecycle == Lifecycle.State.RESUMED) {
            delay(boundary - Clock.System.now().toEpochMilliseconds())
            now = Clock.System.now().toEpochMilliseconds()
        }
    }
    return remember(days, next) { PrayerDays(today, next) }
}

/**
 * The row to point at for this setting. What depends on another setting is folded away while that one is off: the
 * search then leads to the one that brings it back, and leaves it to the reader to turn it on.
 */
internal fun SettingId.shownWith(settings: ReminderSettings): SettingId =
    when (this) {
        SettingId.BEFORE_ADHAN, SettingId.IQAMA_ALERT -> {
            if (settings.prayers.isEmpty()) SettingId.PRAYER_ALERTS else this
        }

        else -> {
            this
        }
    }

/** The place the times are for; it opens the location sheet. */
@Composable
internal fun LocationButton(
    settings: ReminderSettings,
    onClick: () -> Unit,
) {
    val name = settings.place().name ?: stringResource(Res.string.reminders_my_location)
    OutlinedButton(
        shapes = ButtonDefaults.shapes(),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint),
    ) {
        Icon(painterResource(Res.drawable.ic_location), null, Modifier.size(18.dp))
        Text(name, Modifier.padding(start = 4.dp).widthIn(max = 140.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What keeps the alerts from sounding, above them all: nothing below works until the reader has seen to it. */
@Composable
private fun PermissionStatus() {
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    val exact by Reminders.exactAllowed.collectAsStateWithLifecycle()
    val shape = ListItemDefaults.segmentedShapes(index = 0, count = 1)
    when {
        !allowed -> {
            BlockedCard()
        }

        !Reminders.isIos && !exact -> {
            SettingsRow(
                title = stringResource(Res.string.reminders_exact),
                summary = stringResource(Res.string.reminders_exact_hint),
                shapes = shape,
                onClick = Reminders::requestExactAlarms,
            )
        }
    }
}

/** Not a row among the others, as all of them wait for it. */
@Composable
private fun BlockedCard() {
    val colors = AyWaBayanThemeTokens.colors
    val swatch = colors.bookmarkOrange
    RoundCard(color = swatch.selection) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(Res.drawable.ic_warning), null, Modifier.size(24.dp), swatch.icon)
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.reminders_blocked),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Text(stringResource(Res.string.reminders_blocked_hint), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button(
            onClick = Reminders::requestPermission,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
            // The text's own colour: the orange of the icon is too light under words.
            colors = ButtonDefaults.buttonColors(containerColor = colors.text, contentColor = swatch.selection),
        ) { Text(stringResource(Res.string.reminders_blocked_allow)) }
    }
}

/** iOS holds the next 60 alerts only, so the app has to be opened for more: said under the alerts it speaks of. */
@Composable
internal fun ScheduledAheadNote(settings: ReminderSettings) {
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    if (Reminders.isIos && settings.enabled && allowed) SettingsNote(Res.string.reminders_ios_refresh)
}

@Composable
internal fun SettingsNote(vararg labels: StringResource) {
    Text(
        labels.map { stringResource(it) }.joinToString(" ").displayDigits(),
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
    )
}
