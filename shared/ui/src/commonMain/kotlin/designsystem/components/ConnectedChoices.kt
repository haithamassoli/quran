package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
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
    ConnectedRow(modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, label ->
            val checked = isSelected(index)
            ToggleButton(
                checked = checked,
                onCheckedChange = { onToggle(index) },
                modifier =
                    Modifier.semantics {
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

/** Buttons side by side, all as tall as the tallest and as wide as [sharesOf] says. */
@Composable
private fun ConnectedRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = Layout(content, modifier) { buttons, constraints ->
    if (buttons.isEmpty()) return@Layout layout(0, 0) {}
    val gap = ButtonGroupDefaults.ConnectedSpaceBetween.roundToPx()
    val gaps = gap * (buttons.size - 1)
    // The narrowest a button can be without breaking a word of its label.
    val words = buttons.map { it.minIntrinsicWidth(Constraints.Infinity) }
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else words.max() * buttons.size + gaps
    val shares = sharesOf((width - gaps).coerceAtLeast(0), words)
    val height = buttons.indices.maxOf { buttons[it].minIntrinsicHeight(shares[it]) }
    val placed = buttons.mapIndexed { index, button -> button.measure(Constraints.fixed(shares[index], height)) }
    layout(width, height) {
        var x = 0
        placed.forEach {
            it.placeRelative(x, 0)
            x += it.width + gap
        }
    }
}

/**
 * [width] in equal shares, except that one with a longer word takes the width of the word: with large text on a narrow
 * phone an equal share breaks «صفحات» before its last letter. Equal all the same when there is no room for the words.
 */
internal fun sharesOf(
    width: Int,
    words: List<Int>,
): List<Int> {
    val shares = IntArray(words.size)
    var left = width
    val fits = words.sum() <= width
    words.indices.sortedByDescending { words[it] }.forEachIndexed { done, index ->
        val even = left / (words.size - done)
        shares[index] = if (fits) maxOf(even, words[index]) else even
        left -= shares[index]
    }
    return shares.toList()
}
