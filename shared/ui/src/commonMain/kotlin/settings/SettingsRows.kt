package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

// The rows of Ayah's PreferenceFragmentCompat screen (AyahPreferenceCategory, AyahPreference,
// AyahCheckBoxPreference): see ayahapp-re/specs/02-chrome-ui.md §2, §3 and §4.7.

/** A category label: 14 sp bold in the secondary text colour. */
@Composable
internal fun SettingsCategory(title: String) {
    Text(
        text = title,
        color = AyWaBayanThemeTokens.colors.secondaryText,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp)
                .semantics { heading() },
    )
}

/** The 1 dp line Ayah draws between categories (onSurface at 12 %). */
@Composable
internal fun SettingsCategoryDivider() {
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
}

/** A row that opens something: a dialog or another screen. */
@Composable
internal fun SettingsRow(
    title: String,
    onClick: () -> Unit,
    summary: String? = null,
) {
    SettingsRowLayout(title = title, summary = summary, modifier = Modifier.clickable(onClick = onClick))
}

/**
 * A row with a checkbox at its end. The whole row toggles; the checkbox is tinted with the accent in every
 * state, as in Ayah, so even an unchecked box is green (teal in the dark theme).
 */
@Composable
internal fun SettingsCheckboxRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    SettingsRowLayout(
        title = title,
        summary = summary,
        modifier = Modifier.toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Checkbox),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors =
                CheckboxDefaults.colors(
                    checkedColor = colors.tint,
                    uncheckedColor = colors.tint,
                    checkmarkColor = MaterialTheme.colorScheme.background,
                ),
        )
    }
}

/** A row whose control sits at its end, such as the swatches of a colour or a stepper. */
@Composable
internal fun SettingsControlRow(
    title: String,
    summary: String? = null,
    control: @Composable () -> Unit,
) {
    SettingsRowLayout(title = title, summary = summary, trailing = control)
}

@Composable
private fun SettingsRowLayout(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = colors.textLegacy, fontSize = 16.sp)
            if (summary != null) {
                Text(text = summary, color = colors.tertiaryText, fontSize = 14.sp)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(16.dp))
            trailing()
        }
    }
}
