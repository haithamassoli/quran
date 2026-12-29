package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.choiceBorder
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.plans_adopt
import com.haithamassoli.aywabayan.ui.resources.plans_change
import com.haithamassoli.aywabayan.ui.resources.plans_move
import com.haithamassoli.aywabayan.ui.resources.plans_move_less
import com.haithamassoli.aywabayan.ui.resources.plans_move_line
import com.haithamassoli.aywabayan.ui.resources.plans_raise
import com.haithamassoli.aywabayan.ui.resources.plans_raise_line
import com.haithamassoli.aywabayan.ui.wird.dateText
import org.jetbrains.compose.resources.stringResource

/** One way to bring a late plan back in order: what changes, [from] and [to], what stays ([line]), and [adopt] it. */
internal class WayOut(
    val title: String,
    val from: String,
    val to: String,
    val line: String,
    val adopt: () -> Unit,
)

/** More a day, for the same [day]. */
@Composable
internal fun raiseWay(
    from: String,
    to: String,
    day: String,
    adopt: () -> Unit,
) = WayOut(stringResource(Res.string.plans_raise), from, to, stringResource(Res.string.plans_raise_line, day), adopt)

/** A later day, for the same [amount] unless it is [less]. A year both days are in is said once, or the two would not fit a line. */
@Composable
internal fun moveWay(
    from: Int,
    to: Int,
    today: Int,
    amount: String,
    less: Boolean = false,
    adopt: () -> Unit,
) = WayOut(
    stringResource(Res.string.plans_move),
    dateText(from, today = to),
    dateText(to, today),
    stringResource(if (less) Res.string.plans_move_less else Res.string.plans_move_line, amount),
    adopt,
)

/** The ways out of being late, each with what it comes to: nothing changes before one of them is adopted. */
@Composable
internal fun WaysOutSheet(
    title: String,
    line: String,
    ways: List<WayOut>,
    close: () -> Unit,
) {
    var at by rememberSaveable { mutableIntStateOf(0) }
    val chosen = ways.getOrNull(at) ?: ways.firstOrNull() ?: return
    val sideways = LocalWindowShape.current.sideways
    val adopt =
        @Composable {
            PrimaryButton(
                stringResource(Res.string.plans_adopt),
                {
                    close()
                    chosen.adopt()
                },
            )
        }
    ModalSheet(onDismiss = close, containerColor = AyWaBayanThemeTokens.colors.groupedBackground) {
        SheetColumns(
            gap = 12.dp,
            first = {
                Column(Modifier.padding(horizontal = 4.dp)) {
                    SheetTitle(title)
                    Hint(line)
                }
                if (sideways) adopt()
            },
            modifier = Modifier.padding(horizontal = 16.dp),
            columnPadding = PaddingValues(bottom = 16.dp),
            columnGap = 20.dp,
        ) {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ways.forEachIndexed { index, way -> WayCard(way, way === chosen) { at = index } }
            }
            if (!sideways) adopt()
        }
    }
}

@Composable
private fun WayCard(
    way: WayOut,
    chosen: Boolean,
    choose: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Surface(
        selected = chosen,
        onClick = choose,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
        shape = CardShape,
        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else colors.secondaryGroupedBackground,
        contentColor = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else colors.text,
        border = choiceBorder(chosen),
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(way.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(Res.string.plans_change, way.from, way.to),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(way.line, style = MaterialTheme.typography.bodyMedium)
            }
            RadioButton(selected = chosen, onClick = null)
        }
    }
}
