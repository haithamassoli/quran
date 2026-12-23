package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.MomentKind
import com.haithamassoli.aywabayan.ui.reminders.PrayerMoment
import com.haithamassoli.aywabayan.ui.reminders.PrayerPlanner
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderDay
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.place
import com.haithamassoli.aywabayan.ui.reminders.prayerMoment
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.digits_indic
import com.haithamassoli.aywabayan.ui.resources.digits_western
import com.haithamassoli.aywabayan.ui.resources.ic_location
import com.haithamassoli.aywabayan.ui.resources.reminders_add_widgets
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr
import com.haithamassoli.aywabayan.ui.resources.reminders_digits
import com.haithamassoli.aywabayan.ui.resources.reminders_elapsed_label
import com.haithamassoli.aywabayan.ui.resources.reminders_exact
import com.haithamassoli.aywabayan.ui.resources.reminders_exact_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_hours
import com.haithamassoli.aywabayan.ui.resources.reminders_in
import com.haithamassoli.aywabayan.ui.resources.reminders_ios_refresh
import com.haithamassoli.aywabayan.ui.resources.reminders_iqama_label
import com.haithamassoli.aywabayan.ui.resources.reminders_minutes
import com.haithamassoli.aywabayan.ui.resources.reminders_my_location
import com.haithamassoli.aywabayan.ui.resources.reminders_next
import com.haithamassoli.aywabayan.ui.resources.reminders_permission
import com.haithamassoli.aywabayan.ui.resources.reminders_permission_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_prayer
import com.haithamassoli.aywabayan.ui.resources.reminders_seconds_short
import com.haithamassoli.aywabayan.ui.resources.reminders_since
import com.haithamassoli.aywabayan.ui.resources.reminders_title
import com.haithamassoli.aywabayan.ui.resources.reminders_today
import com.haithamassoli.aywabayan.ui.resources.reminders_tomorrow
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets_android
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets_ios
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

// Give both samples room on narrow phones without crowding the Arabic label.
private const val DIGIT_CHOICES_WEIGHT = 1.3f

/** The tabs of «الصلاة والأذكار». */
internal enum class RemindersTab(
    val title: StringResource,
) {
    PRAYER(Res.string.reminders_prayer),
    DHIKR(Res.string.reminders_dhikr),
    WIDGETS(Res.string.reminders_widgets),
}

/**
 * The selected city sets the clock for all three sections, even when notifications are off. Opened from the search of
 * Settings, the screen starts on the tab of the [setting] found and points at it, once.
 */
@Composable
internal fun RemindersScreen(
    onBack: () -> Unit,
    setting: SettingId? = null,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf((setting?.tab ?: RemindersTab.PRAYER).ordinal) }
    var pointed by rememberSaveable { mutableStateOf(false) }
    val reveal = remember { SettingsReveal(setting?.takeUnless { pointed }?.shownWith(settings)) }
    LaunchedEffect(Unit) { pointed = true }
    var sheet by rememberSaveable { mutableStateOf<PrayerSheet?>(null) }
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    // Yesterday too: just after midnight its Isha may still wait for its iqama.
    val days = remember(now, settings, ReminderDigits.western) { PrayerPlanner(settings).days(now, 3, first = -1) }
    val (yesterday, today, tomorrow) = days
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
    val open = { next: PrayerSheet -> sheet = next }
    PrayerSheetHost(sheet, settings) { sheet = null }

    CompositionLocalProvider(LocalSettingsReveal provides reveal) {
        SettingsPage(stringResource(Res.string.reminders_title), onBack) {
            ConnectedChoices(
                labels = RemindersTab.entries.map { stringResource(it.title) },
                selectedIndex = selected,
                onSelect = { selected = it },
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Setting(SettingId.DIGITS) { ReminderDigitSelector() }
            val section = RemindersTab.entries[selected]
            if (section != RemindersTab.WIDGETS) {
                PrayerCard(settings, yesterday, today, tomorrow) { open(PrayerSheet.LOCATION) }
                if (settings.enabled) PermissionStatus()
            }
            when (section) {
                RemindersTab.PRAYER -> {
                    PrayerSettings(settings, today.prayers, open)
                }

                RemindersTab.DHIKR -> {
                    DhikrSettings(settings)
                }

                RemindersTab.WIDGETS -> {
                    WidgetGallery(settings, today, next) { open(PrayerSheet.LOCATION) }
                    Setting(SettingId.LIVE_ACTIVITIES) { LiveActivitySettings(settings) }
                    WidgetGuide()
                    Setting(SettingId.PERMISSIONS) { WidgetPermissions(settings) }
                }
            }
        }
    }
}

/**
 * The row to point at for this setting. What depends on another setting is folded away while that one is off: the
 * search then leads to the one that brings it back, and leaves it to the reader to turn it on.
 */
internal fun SettingId.shownWith(settings: ReminderSettings): SettingId =
    when (this) {
        SettingId.BEFORE_ADHAN, SettingId.WASILAH, SettingId.IQAMA_ALERT -> {
            if (settings.prayers.isEmpty()) SettingId.PRAYER_ALERTS else this
        }

        else -> {
            this
        }
    }

@Composable
private fun ReminderDigitSelector() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.reminders_digits), modifier = Modifier.weight(1f))
        ConnectedChoices(
            labels = listOf(stringResource(Res.string.digits_indic), stringResource(Res.string.digits_western)),
            selectedIndex = if (ReminderDigits.western) 1 else 0,
            onSelect = { ReminderDigits.select(it == 1) },
            modifier = Modifier.weight(DIGIT_CHOICES_WEIGHT),
        )
    }
}

/**
 * The next adhan and the time left, or, while the reader asked for it, the iqama still to come or the time since the
 * adhan. Ticks each minute, or each second with «الثواني», only while the card is on a screen in front.
 */
@Composable
private fun PrayerCard(
    settings: ReminderSettings,
    yesterday: ReminderDay,
    today: ReminderDay,
    tomorrow: ReminderDay,
    openLocation: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(lifecycle, settings.seconds, visible) {
        if (lifecycle != Lifecycle.State.RESUMED || !visible) return@LaunchedEffect
        val step = if (settings.seconds) SECOND_MILLIS else MINUTE_MILLIS
        while (true) {
            now = Clock.System.now().toEpochMilliseconds()
            delay(step - now % step)
        }
    }
    val moment = prayerMoment(now, yesterday, today, tomorrow, settings)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.secondaryGroupedBackground,
        modifier = Modifier.onVisibilityChanged { visible = it },
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MomentText(moment, settings.seconds, Modifier.weight(1f))
                LocationButton(settings, openLocation)
            }
            PrayerTimes(today, moment.prayer, showIqama = settings.showIqama)
        }
    }
}

/** What the card leads with: the kind of moment, the prayer and its time, and the time left or passed. */
@Composable
private fun MomentText(
    moment: PrayerMoment,
    seconds: Boolean,
    modifier: Modifier = Modifier,
) {
    val type = MaterialTheme.typography
    Column(modifier.padding(start = 4.dp).semantics(mergeDescendants = true) {}) {
        val label =
            when (moment.kind) {
                MomentKind.NEXT -> Res.string.reminders_next
                MomentKind.IQAMA -> Res.string.reminders_iqama_label
                MomentKind.ELAPSED -> Res.string.reminders_elapsed_label
            }
        Text(stringResource(label), style = type.labelLarge, color = MaterialTheme.colorScheme.primary)
        val prayer = moment.prayer
        val name = if (moment.tomorrow) stringResource(Res.string.reminders_tomorrow, prayer.name) else prayer.name
        val time = if (moment.kind == MomentKind.IQAMA) prayer.iqamaTime else prayer.time
        Text("$name  $time", style = type.titleLargeEmphasized)
        val elapsed = moment.kind == MomentKind.ELAPSED
        val duration = durationLabel(moment.millis, seconds, roundUp = !elapsed)
        Text(
            stringResource(if (elapsed) Res.string.reminders_since else Res.string.reminders_in, duration),
            style = type.titleSmallEmphasized,
            color = AyWaBayanThemeTokens.colors.tint,
        )
    }
}

private const val SECOND_MILLIS = 1_000L
private const val MINUTE_MILLIS = 60_000L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L

/** «١ س ٢٣ د»: minutes rounded up for a countdown, so «بعد ٠ د» never shows before the time has come. */
@Composable
private fun durationLabel(
    millis: Long,
    seconds: Boolean,
    roundUp: Boolean,
): String {
    val total =
        if (seconds ||
            !roundUp
        ) {
            millis / SECOND_MILLIS
        } else {
            (millis + MINUTE_MILLIS - 1) / MINUTE_MILLIS * SECONDS_PER_MINUTE
        }
    val hours = total / (SECONDS_PER_MINUTE * MINUTES_PER_HOUR)
    val minutes = total / SECONDS_PER_MINUTE % MINUTES_PER_HOUR
    val parts =
        buildList {
            if (hours > 0) add(stringResource(Res.string.reminders_hours, hours.toString().displayDigits()))
            if (hours > 0 || minutes > 0 || !seconds) {
                add(stringResource(Res.string.reminders_minutes, minutes.toString().displayDigits()))
            }
            if (seconds) {
                add(
                    stringResource(
                        Res.string.reminders_seconds_short,
                        (total % SECONDS_PER_MINUTE).toString().displayDigits(),
                    ),
                )
            }
        }
    return parts.joinToString(" ")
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

@Composable
internal fun PrayerTimes(
    today: ReminderDay,
    highlighted: PrayerTime,
    showIqama: Boolean = false,
) {
    val type = MaterialTheme.typography
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(Res.string.reminders_today, today.city)
    FlowRow(
        Modifier.fillMaxWidth().semantics { contentDescription = title },
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        for (prayer in today.prayers) {
            val upcoming = prayer == highlighted
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (upcoming) scheme.primaryContainer else Color.Transparent,
                contentColor = if (upcoming) scheme.onPrimaryContainer else scheme.onSurface,
            ) {
                Column(
                    Modifier.padding(6.dp).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(prayer.name, style = type.labelLarge)
                    Text(prayer.time, style = type.titleSmallEmphasized)
                    if (showIqama) {
                        val iqama = stringResource(Res.string.reminders_iqama_label) + " " + prayer.iqamaTime
                        Text(
                            prayer.iqamaTime,
                            Modifier.semantics { contentDescription = iqama },
                            style = type.labelMedium,
                            color = LocalContentColor.current.copy(alpha = IQAMA_ALPHA),
                        )
                    }
                }
            }
        }
    }
}

private const val IQAMA_ALPHA = 0.72f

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
        stringResource(label).displayDigits(),
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
    )
}

@Composable
private fun WidgetGuide() {
    SettingsCategory(stringResource(Res.string.reminders_add_widgets))
    val steps = if (Reminders.isIos) Res.string.reminders_widgets_ios else Res.string.reminders_widgets_android
    Text(stringResource(steps).displayDigits(), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
}
