package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.BackgroundAccess
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import com.haithamassoli.aywabayan.ui.resources.reminders_access
import com.haithamassoli.aywabayan.ui.resources.reminders_access_allowed
import com.haithamassoli.aywabayan.ui.resources.reminders_access_background
import com.haithamassoli.aywabayan.ui.resources.reminders_access_battery
import com.haithamassoli.aywabayan.ui.resources.reminders_access_exact
import com.haithamassoli.aywabayan.ui.resources.reminders_access_notifications
import com.haithamassoli.aywabayan.ui.resources.reminders_access_optimized
import com.haithamassoli.aywabayan.ui.resources.reminders_access_refresh_off
import com.haithamassoli.aywabayan.ui.resources.reminders_access_restricted
import com.haithamassoli.aywabayan.ui.resources.reminders_access_unrestricted
import com.haithamassoli.aywabayan.ui.resources.reminders_add_widgets
import com.haithamassoli.aywabayan.ui.resources.reminders_exact_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_live
import com.haithamassoli.aywabayan.ui.resources.reminders_live_android
import com.haithamassoli.aywabayan.ui.resources.reminders_live_ios
import com.haithamassoli.aywabayan.ui.resources.reminders_permission_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets_android
import com.haithamassoli.aywabayan.ui.resources.reminders_widgets_ios
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Keep the system status visible even before any reminders are enabled. */
@Composable
internal fun WidgetPermissions(settings: ReminderSettings) {
    val allowed by Reminders.allowed.collectAsStateWithLifecycle()
    val exact by Reminders.exactAllowed.collectAsStateWithLifecycle()
    SettingsCategory(stringResource(Res.string.reminders_access))
    SettingsSwitchRow(
        title = stringResource(Res.string.reminders_live),
        summary =
            stringResource(
                if (Reminders.isIos) Res.string.reminders_live_ios else Res.string.reminders_live_android,
            ),
        checked = settings.liveWidget,
        onCheckedChange = { Reminders.save(settings.copy(liveWidget = it)) },
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
    )
    BackgroundRow()
    if (!Reminders.isIos) {
        AccessRow(
            Res.string.reminders_access_exact,
            if (exact) Res.string.reminders_access_allowed else Res.string.reminders_exact_hint,
            ready = exact,
            onClick = if (exact) null else Reminders::requestExactAlarms,
        )
    }
    AccessRow(
        Res.string.reminders_access_notifications,
        if (allowed) Res.string.reminders_access_allowed else Res.string.reminders_permission_hint,
        ready = allowed,
        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
        onClick = Reminders::requestPermission,
    )
}

@Composable
private fun BackgroundRow() {
    val access by Reminders.background.collectAsStateWithLifecycle()
    val restricted = access == BackgroundAccess.RESTRICTED
    val summary =
        when {
            Reminders.isIos && restricted -> Res.string.reminders_access_refresh_off
            Reminders.isIos -> Res.string.reminders_access_allowed
            restricted -> Res.string.reminders_access_restricted
            access == BackgroundAccess.OPTIMIZED -> Res.string.reminders_access_optimized
            else -> Res.string.reminders_access_unrestricted
        }
    AccessRow(
        if (Reminders.isIos) Res.string.reminders_access_background else Res.string.reminders_access_battery,
        summary,
        ready = !restricted,
        onClick = Reminders::openBackgroundSettings,
    )
}

@Composable
private fun AccessRow(
    title: StringResource,
    summary: StringResource,
    ready: Boolean,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    onClick: (() -> Unit)? = null,
) {
    val label = @Composable { Text(stringResource(title)) }
    val detail = @Composable { Text(stringResource(summary)) }
    val icon = @Composable { AccessIcon(ready) }
    if (onClick == null) {
        SegmentedListItem(
            shapes = shapes,
            colors = settingsItemColors(),
            supportingContent = detail,
            trailingContent = icon,
            content = label,
        )
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = settingsItemColors(),
            supportingContent = detail,
            trailingContent = icon,
            content = label,
        )
    }
}

// The visible explanation carries the status for screen readers.
@Composable
private fun AccessIcon(ready: Boolean) {
    val colors = AyWaBayanThemeTokens.colors
    if (ready) {
        Icon(painterResource(Res.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary)
    } else {
        Icon(painterResource(Res.drawable.ic_warning), null, tint = colors.bookmarkOrange.icon)
    }
}

/** How a widget is put on the home screen, under the pictures of the widgets. */
@Composable
internal fun WidgetGuide() {
    SettingsCategory(stringResource(Res.string.reminders_add_widgets))
    val steps = if (Reminders.isIos) Res.string.reminders_widgets_ios else Res.string.reminders_widgets_android
    Text(stringResource(steps).displayDigits(), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
}
