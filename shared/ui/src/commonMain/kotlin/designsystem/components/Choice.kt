package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import org.jetbrains.compose.resources.painterResource

/** The selected value stays visible on the control even when a long list of options needs to scroll. */
@Composable
internal fun <T> Choice(
    selected: T,
    values: Iterable<T>,
    label: @Composable (T) -> String,
    change: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            shapes = ButtonDefaults.shapes(),
            onClick = { open = true },
            contentPadding = PaddingValues(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint),
        ) {
            Text(label(selected))
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.rotate(DOWN).size(18.dp))
        }
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            val options = values.toList()
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                options.forEachIndexed { index, value ->
                    SelectableDropdownMenuItem(
                        selected = selected == value,
                        shapes = MenuDefaults.itemShape(index, options.size),
                        text = { Text(label(value)) },
                        onClick = {
                            open = false
                            change(value)
                        },
                    )
                }
            }
        }
    }
}

private const val DOWN = 90f
