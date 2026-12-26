package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.components.ChoiceChip
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.digits_indic
import com.haithamassoli.aywabayan.ui.resources.digits_western
import com.haithamassoli.aywabayan.ui.resources.reminders_digits
import com.haithamassoli.aywabayan.ui.resources.reminders_live
import com.haithamassoli.aywabayan.ui.resources.reminders_live_android
import com.haithamassoli.aywabayan.ui.resources.reminders_live_ios
import com.haithamassoli.aywabayan.ui.resources.settings_widgets
import com.haithamassoli.aywabayan.ui.resources.widgets_all
import com.haithamassoli.aywabayan.ui.resources.widgets_digits_all
import com.haithamassoli.aywabayan.ui.resources.widgets_options
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * «أدوات الشاشة الرئيسية»: a picture of every widget with the way to add it, all of them or one kind, and what the reader
 * can choose about them. Opened from the search of Settings, it points at the [setting] found, once.
 */
@Composable
internal fun WidgetsScreen(
    onBack: () -> Unit,
    setting: SettingId? = null,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(WidgetKind.entries.firstOrNull { it.setting == setting }) }
    var choosingPlace by rememberSaveable { mutableStateOf(false) }
    PrayerSheetHost(PrayerSheet.LOCATION.takeIf { choosingPlace }, settings) { choosingPlace = false }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // A choice shows its widgets from the first one, wherever the list stood.
    val choose = { next: WidgetKind? ->
        kind = next
        scope.launch { scroll.scrollTo(0) }
        Unit
    }
    PointingAt(setting) {
        SettingsPage(
            stringResource(Res.string.settings_widgets),
            onBack,
            scroll = scroll,
            header = { KindFilter(kind, choose) },
        ) {
            WidgetGallery(settings, rememberPrayerDays(settings), kind) { choosingPlace = true }
            SettingsCategory(stringResource(Res.string.widgets_options))
            WidgetOptions(settings)
            if (kind == null || kind == WidgetKind.PRAYER) {
                Setting(SettingId.LIVE_ACTIVITIES) { LiveActivitySettings(settings) }
            }
        }
    }
}

/**
 * One line that scrolls sideways where it does not fit, so that it never takes the room of a widget. The chosen kind is
 * brought into view: a large text size can leave it past the edge, also when the search opened the screen with it.
 */
@Composable
private fun KindFilter(
    kind: WidgetKind?,
    choose: (WidgetKind?) -> Unit,
) {
    val chosen = remember { BringIntoViewRequester() }
    LaunchedEffect(kind) {
        // The chip has no place on the screen before the first frame is laid out.
        withFrameNanos {}
        chosen.bringIntoView()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (listOf(null) + WidgetKind.offered()).forEach { shown ->
            val selected = kind == shown
            Box(if (selected) Modifier.bringIntoViewRequester(chosen) else Modifier) {
                ChoiceChip(stringResource(shown?.label ?: Res.string.widgets_all), selected) { choose(shown) }
            }
        }
    }
}

@Composable
private fun WidgetOptions(settings: ReminderSettings) {
    val looks by WidgetLooks.state.collectAsStateWithLifecycle()
    Setting(SettingId.DIGITS) {
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
            colors = settingsItemColors(),
            verticalAlignment = Alignment.CenterVertically,
            supportingContent = { Text(stringResource(Res.string.widgets_digits_all)) },
            trailingContent = {
                ConnectedChoices(
                    labels = listOf(stringResource(Res.string.digits_indic), stringResource(Res.string.digits_western)),
                    // Neither where a widget has digits of its own, so that either can be chosen for all.
                    selectedIndex = WidgetLooks.commonDigits(looks)?.let { if (it) 1 else 0 } ?: -1,
                    onSelect = { WidgetLooks.selectDigits(it == 1) },
                    modifier = Modifier.width(DigitChoices),
                )
            },
        ) { Text(stringResource(Res.string.reminders_digits)) }
    }
    Setting(SettingId.LIVE_WIDGET) {
        SettingsSwitchRow(
            title = stringResource(Res.string.reminders_live),
            summary =
                stringResource(
                    if (Reminders.isIos) Res.string.reminders_live_ios else Res.string.reminders_live_android,
                ),
            checked = settings.liveWidget,
            onCheckedChange = { Reminders.save(settings.copy(liveWidget = it)) },
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
        )
    }
}

/** Room for both samples beside the name of the row on a narrow phone. */
private val DigitChoices = 168.dp
