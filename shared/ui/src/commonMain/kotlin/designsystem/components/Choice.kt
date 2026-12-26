package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.SelectableMenuItemColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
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
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes(), border = AyWaBayanThemeTokens.colors.edgeStroke) {
                options.forEachIndexed { index, value ->
                    MenuChoice(label(value), selected == value, index, options.size) {
                        open = false
                        change(value)
                    }
                }
            }
        }
    }
}

private const val DOWN = 90f

/** One of the [count] items of a menu of choices, with a check after the [chosen] one. */
@Composable
internal fun MenuChoice(
    name: String,
    chosen: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    SelectableDropdownMenuItem(
        selected = chosen,
        colors = selectedMenuItemColors(),
        shapes = MenuDefaults.itemShape(index, count),
        text = { Text(name) },
        trailingContent = { MenuCheck(chosen) },
        onClick = onClick,
    )
}

/**
 * The chosen item of every dropdown menu: the accent's container and text, as on the reader's mode menu, so a chosen
 * item looks the same in every menu. Material's default would take the tertiary container, the orange the app keeps
 * for a highlighted card.
 */
@Composable
internal fun selectedMenuItemColors(): SelectableMenuItemColors =
    MenuDefaults.selectableItemColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

/** The check after the chosen item of a menu; the others keep its width, so their labels line up with it. */
@Composable
internal fun MenuCheck(chosen: Boolean) {
    if (chosen) {
        Icon(painterResource(Res.drawable.ic_check), null, tint = AyWaBayanThemeTokens.colors.tint)
    } else {
        Spacer(Modifier.width(24.dp))
    }
}
