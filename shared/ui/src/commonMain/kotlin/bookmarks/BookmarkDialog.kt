package com.haithamassoli.aywabayan.ui.bookmarks

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_dialog_cancel
import com.haithamassoli.aywabayan.ui.resources.bookmark_dialog_edit
import com.haithamassoli.aywabayan.ui.resources.bookmark_dialog_new
import com.haithamassoli.aywabayan.ui.resources.bookmark_dialog_save
import org.jetbrains.compose.resources.stringResource

/**
 * The name and colour of a bookmark: Ayah's «اسم الفاصل» alert with a row of colours under the name. A blank
 * name names the bookmark after its colour, which the empty field shows as its placeholder.
 *
 * @param slot the bookmark to edit, or `null` to create one in [newColor].
 */
@Composable
internal fun BookmarkDialog(
    slot: BookmarkSlot?,
    newColor: BookmarkColor,
    onSave: (name: String, color: BookmarkColor) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    var name by rememberSaveable { mutableStateOf(slot?.name.orEmpty()) }
    var color by rememberSaveable { mutableStateOf(slot?.color ?: newColor) }
    val preview by animateColorAsState(colors.bookmark(color).icon, MaterialTheme.motionScheme.fastEffectsSpec())
    val save = { onSave(name, color) }
    val title = if (slot == null) Res.string.bookmark_dialog_new else Res.string.bookmark_dialog_edit
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.groupedBackground,
        title = { Text(text = stringResource(title), color = colors.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                BookmarkIcon(filled = true, tint = preview, modifier = Modifier.size(56.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(color.label)) },
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text,
                            focusedBorderColor = colors.tint,
                            cursorColor = colors.tint,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
                ColorPicker(selected = color, onSelect = { color = it })
            }
        },
        confirmButton = {
            TextButton(onClick = save, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.bookmark_dialog_save), color = colors.tint)
            }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) {
                Text(stringResource(Res.string.bookmark_dialog_cancel), color = colors.tint)
            }
        },
    )
}

/** Keep a full touch target per colour on narrow screens. The selected swatch also changes shape. */
@Composable
private fun ColorPicker(
    selected: BookmarkColor,
    onSelect: (BookmarkColor) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        maxItemsInEachRow = 3,
    ) {
        BookmarkColor.entries.forEach { color ->
            val swatch = AyWaBayanThemeTokens.colors.bookmark(color).icon
            val label = stringResource(color.label)
            val checked = color == selected
            val corner by animateDpAsState(if (checked) 10.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec())
            val shape = RoundedCornerShape(corner)
            Box(
                modifier =
                    Modifier
                        .selectable(selected = checked, onClick = { onSelect(color) }, role = Role.RadioButton)
                        .semantics { contentDescription = label }
                        .size(48.dp)
                        .padding(4.dp)
                        .border(2.dp, if (checked) swatch else Color.Transparent, shape)
                        .padding(5.dp)
                        .background(swatch, shape),
            )
        }
    }
}
