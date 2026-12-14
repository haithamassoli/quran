package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** A single choice. Match the tallest label when Arabic wraps, keeping all the options visible together. */
@Composable
internal fun ConnectedChoices(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ConnectedToggles(
        labels = labels,
        isSelected = { it == selectedIndex },
        onToggle = { if (it != selectedIndex) onSelect(it) },
        modifier = modifier.selectableGroup(),
        singleChoice = true,
    )
}

/** Independent switches by default. [ConnectedChoices] gives the same buttons radio semantics. */
@Composable
internal fun ConnectedToggles(
    labels: List<String>,
    isSelected: (Int) -> Boolean,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
    singleChoice: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        labels.forEachIndexed { index, label ->
            val checked = isSelected(index)
            ToggleButton(
                checked = checked,
                onCheckedChange = { onToggle(index) },
                modifier =
                    Modifier.weight(1f).fillMaxHeight().semantics {
                        if (singleChoice) {
                            role = Role.RadioButton
                            selected = checked
                        } else {
                            role = Role.Checkbox
                        }
                    },
                shapes =
                    when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                colors =
                    ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            ) {
                val type = MaterialTheme.typography
                Text(
                    label,
                    style = if (checked) type.labelLargeEmphasized else type.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
