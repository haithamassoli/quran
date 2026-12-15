package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One choice out of a few, as connected buttons in rows of [columns]: the block is round at its outer corners only,
 * and the chosen button is round all over and filled. A last row with fewer entries shares its width between them.
 * A [reselectable] grid also answers a tap on the chosen entry: a setting that starts something, such as a timer,
 * starts it again.
 */
@Composable
internal fun <T> ChoiceGrid(
    entries: List<T>,
    selected: T,
    columns: Int,
    choose: (T) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 52.dp,
    reselectable: Boolean = false,
    content: @Composable (T) -> Unit,
) {
    val rows = entries.chunked(columns)
    Column(
        modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        rows.forEachIndexed { r, row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                row.forEachIndexed { c, entry ->
                    val checked = entry == selected
                    val shape = cornersAt(r == 0, r == rows.lastIndex, c == 0, c == row.lastIndex)
                    ToggleButton(
                        checked = checked,
                        onCheckedChange = { if (!checked || reselectable) choose(entry) },
                        modifier =
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = minHeight).semantics {
                                role = Role.RadioButton
                                this.selected = checked
                            },
                        shapes = ToggleButtonShapes(shape, RoundedCornerShape(Inner), CircleShape),
                        colors =
                            ToggleButtonDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        content(entry)
                    }
                }
            }
        }
    }
}

/** Start and end follow the layout, so the block's rounded corners stay outside in right to left too. */
private fun cornersAt(
    top: Boolean,
    bottom: Boolean,
    start: Boolean,
    end: Boolean,
) = RoundedCornerShape(
    topStart = if (top && start) Outer else Inner,
    topEnd = if (top && end) Outer else Inner,
    bottomEnd = if (bottom && end) Outer else Inner,
    bottomStart = if (bottom && start) Outer else Inner,
)

private val Outer = 24.dp
private val Inner = 8.dp
