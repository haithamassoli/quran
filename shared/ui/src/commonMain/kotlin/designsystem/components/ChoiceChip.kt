package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/** One of a row of chips of which one is chosen: the kinds of search results, the categories of the tafsirs. */
@Composable
internal fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shapes = FilterChipDefaults.shapes(),
        modifier = Modifier.semantics { role = Role.RadioButton },
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
                labelColor = scheme.onSurface,
                selectedContainerColor = scheme.primary,
                selectedLabelColor = scheme.onPrimary,
            ),
    )
}

/**
 * A chip on the accent's light tint while [selected], for filters that stand above a list of coloured cards: the
 * colours of the highlights, the kinds of notes. [ChoiceChip]'s solid accent would outweigh them. [role] is a radio
 * button where one of the chips is always chosen, a checkbox where a second tap clears it.
 */
@Composable
internal fun FilterMark(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    role: Role = Role.RadioButton,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = AyWaBayanThemeTokens.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = leadingIcon,
        shapes = FilterChipDefaults.shapes(),
        modifier = Modifier.semantics { this.role = role },
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = colors.groupedBackground,
                labelColor = colors.text,
                selectedContainerColor = colors.tintHighlight,
                selectedLabelColor = colors.tint,
            ),
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = colors.groupedAccessory,
            ),
    )
}
