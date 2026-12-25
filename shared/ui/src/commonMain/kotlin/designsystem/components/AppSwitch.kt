package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.haithamassoli.aywabayan.ui.designsystem.theme.legibleOn

/**
 * The switch at the end of a row; the whole row toggles it. Use it instead of Material's, whose resting switch is
 * drawn with the scheme's outline alone: that is the pale line around the app's cards, too faint to show a control.
 */
@Composable
internal fun AppSwitch(
    checked: Boolean,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val resting = remember(scheme) { scheme.restingSwitch }
    Switch(
        checked = checked,
        onCheckedChange = null,
        enabled = enabled,
        colors = SwitchDefaults.colors(uncheckedThumbColor = resting, uncheckedBorderColor = resting),
    )
}

/** The thumb and the border of a switch that is off: the outline, as far from its track as WCAG asks of a control. */
internal val ColorScheme.restingSwitch: Color get() = outline.legibleOn(surfaceContainerHighest)
