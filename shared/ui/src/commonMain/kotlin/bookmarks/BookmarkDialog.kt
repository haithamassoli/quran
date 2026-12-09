package io.github.haithamassoli44.quran.ui.bookmarks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.designsystem.theme.bookmark
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.bookmark_dialog_cancel
import io.github.haithamassoli44.quran.ui.resources.bookmark_dialog_edit
import io.github.haithamassoli44.quran.ui.resources.bookmark_dialog_new
import io.github.haithamassoli44.quran.ui.resources.bookmark_dialog_save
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
    val colors = QuranThemeTokens.colors
    var name by rememberSaveable { mutableStateOf(slot?.name.orEmpty()) }
    var color by rememberSaveable { mutableStateOf(slot?.color ?: newColor) }
    val save = { onSave(name, color) }
    val title = if (slot == null) Res.string.bookmark_dialog_new else Res.string.bookmark_dialog_edit
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.groupedBackground,
        title = { Text(text = stringResource(title), color = colors.text) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                BookmarkIcon(filled = true, tint = colors.bookmark(color).icon, modifier = Modifier.size(56.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(color.label), color = colors.tertiaryText) },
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
            TextButton(onClick = save) { Text(stringResource(Res.string.bookmark_dialog_save), color = colors.tint) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.bookmark_dialog_cancel), color = colors.tint)
            }
        },
    )
}

/** Every [BookmarkColor] as a dot; the selected one is ringed in its colour. */
@Composable
private fun ColorPicker(
    selected: BookmarkColor,
    onSelect: (BookmarkColor) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BookmarkColor.entries.forEach { color ->
            val swatch = QuranThemeTokens.colors.bookmark(color).icon
            val label = stringResource(color.label)
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .selectable(
                            selected = color == selected,
                            onClick = { onSelect(color) },
                            role = Role.RadioButton,
                        ).semantics { contentDescription = label }
                        .border(2.dp, if (color == selected) swatch else Color.Transparent, CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(swatch),
            )
        }
    }
}
