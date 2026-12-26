package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** Settings sit on the same two grouped surfaces as the study sheets, including in dark mode. */
@Composable
internal fun settingsItemColors(
    container: Color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
): ListItemColors =
    ListItemDefaults.segmentedColors(
        containerColor = container,
        supportingContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.76f),
        trailingContentColor = MaterialTheme.colorScheme.primary,
    )

@Composable
internal fun SettingsCategory(title: String) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 6.dp)
                .semantics { heading() },
    )
}

@Composable
internal fun SettingsRow(
    title: String,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    summary: String? = null,
    icon: DrawableResource? = null,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = settingsItemColors(),
        leadingContent = icon?.let { { RowIcon(it) } },
        supportingContent = summary?.let { { Text(it) } },
        // Material puts the trailing content at the top once the summary wraps; the chevron belongs to the whole row.
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.mirroredInRtl())
        },
    ) {
        Text(title)
    }
}

/** What a row is about, where the rows of a page are of different things. The title says the same. */
@Composable
private fun RowIcon(icon: DrawableResource) {
    Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
}

/** One choice of a few, all in view. */
@Composable
internal fun SettingsChoicesRow(
    title: String,
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    shapes: ListItemShapes,
) {
    SegmentedListItem(
        shapes = shapes,
        colors = settingsItemColors(),
        supportingContent = {
            ConnectedChoices(labels, selectedIndex, onSelect, Modifier.padding(top = 8.dp))
        },
    ) {
        Text(title)
    }
}

/** One switch for accessibility. Keep the entire row pressable without styling it as a selected list item. */
@Composable
internal fun SettingsSwitchRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    icon: DrawableResource? = null,
) {
    SegmentedListItem(
        onClick = { onCheckedChange(!checked) },
        shapes = shapes,
        modifier =
            Modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            },
        colors = settingsItemColors(),
        leadingContent = icon?.let { { RowIcon(it) } },
        supportingContent = summary?.let { { Text(it) } },
        // Centred like the chevron of SettingsRow, also when the summary wraps.
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = { AppSwitch(checked) },
    ) {
        Text(title)
    }
}

/** A switch this phone cannot offer, with the reason. */
@Composable
internal fun UnavailableSwitchRow(
    title: String,
    reason: String,
    shapes: ListItemShapes,
) {
    SegmentedListItem(
        onClick = {},
        enabled = false,
        shapes = shapes,
        modifier =
            Modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState.Off
            },
        colors = settingsItemColors(),
        supportingContent = {
            // The reason has to stay readable while the switch it explains is dimmed.
            Text(reason, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.76f))
        },
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = { AppSwitch(checked = false, enabled = false) },
    ) {
        Text(title)
    }
}
