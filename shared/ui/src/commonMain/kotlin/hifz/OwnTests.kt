package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzSavedTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.DialogTextField
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.HifzTestRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTestSetupRoute
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_keep
import com.haithamassoli.aywabayan.ui.resources.hifz_keep_name
import com.haithamassoli.aywabayan.ui.resources.hifz_own
import com.haithamassoli.aywabayan.ui.resources.hifz_own_delete
import com.haithamassoli.aywabayan.ui.resources.hifz_own_delete_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_own_delete_title
import com.haithamassoli.aywabayan.ui.resources.hifz_own_edit
import com.haithamassoli.aywabayan.ui.resources.hifz_own_make
import com.haithamassoli.aywabayan.ui.resources.hifz_own_make_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_own_options
import com.haithamassoli.aywabayan.ui.resources.hifz_save
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_delete
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.ic_note_outline
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * «اختباراتي»: the tests the reader put together and kept, each one tap away, and the way to another. [deleting] is
 * the one they are asked whether to delete.
 */
@Composable
internal fun OwnTests(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
    deleting: Long?,
    askDelete: (Long?) -> Unit,
) {
    val tests = now.record.saved
    SectionTitle(Res.string.hifz_own)
    JoinedRows(tests + null) { test, shape ->
        if (test == null) {
            RoundRow(
                stringResource(Res.string.hifz_own_make),
                stringResource(Res.string.hifz_own_make_hint),
                onClick = { doors.open(HifzTestSetupRoute(HifzTestKind.PRACTICE)) },
                shape = shape,
                leading = { IconTile(Res.drawable.ic_add) },
            )
        } else {
            val about = scopeText(test.request.scope)
            val length = lengthText(test.request)
            RoundRow(
                test.name,
                // The name it was offered under says what it is about already.
                if (about == test.name) length else stringResource(Res.string.hifz_history_line, about, length),
                onClick = { doors.open(HifzTestRoute(test.spec)) },
                shape = shape,
                leading = { IconTile(Res.drawable.ic_bookmark_outline) },
                trailing = { Options(test, doors) { askDelete(test.id) } },
            )
        }
    }
    val test = tests.firstOrNull { it.id == deleting } ?: return
    ConfirmDialog(
        stringResource(Res.string.hifz_own_delete_title, test.name),
        stringResource(Res.string.hifz_own_delete_hint),
        stringResource(Res.string.hifz_own_delete),
        stringResource(Res.string.saved_cancel),
        { askDelete(null) },
    ) {
        askDelete(null)
        changes.send(HifzCommand.Unsave(test.id))
    }
}

@Composable
private fun Options(
    test: HifzSavedTest,
    doors: HifzDoors,
    delete: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val exam = test.marking != null
    Box {
        DockIcon(Res.drawable.ic_more_horiz, stringResource(Res.string.hifz_own_options, test.name), { open = true })
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes(), border = AyWaBayanThemeTokens.colors.edgeStroke) {
                DropdownMenuItem(
                    onClick = {
                        open = false
                        doors.open(HifzTestSetupRoute(kindOf(exam), test.id))
                    },
                    text = { Text(stringResource(Res.string.hifz_own_edit)) },
                    shape = MenuDefaults.leadingItemShape,
                    leadingIcon = { Icon(painterResource(Res.drawable.ic_note_outline), null) },
                )
                DropdownMenuItem(
                    onClick = {
                        open = false
                        delete()
                    },
                    text = {
                        Text(stringResource(Res.string.hifz_own_delete), color = MaterialTheme.colorScheme.error)
                    },
                    shape = MenuDefaults.trailingItemShape,
                    leadingIcon = {
                        Icon(painterResource(Res.drawable.ic_delete), null, tint = MaterialTheme.colorScheme.error)
                    },
                )
            }
        }
    }
}

/** Asks for the name to keep a test under, with [name] to begin from. */
@Composable
internal fun KeepDialog(
    name: String,
    close: () -> Unit,
    keep: (String) -> Unit,
) {
    val field = rememberTextFieldState(name)
    val written =
        field.text
            .trim()
            .take(MOST_LETTERS)
            .toString()
    AppDialog(
        onDismissRequest = close,
        title = { Text(stringResource(Res.string.hifz_keep)) },
        text = { DialogTextField(field, stringResource(Res.string.hifz_keep_name), TextFieldLineLimits.SingleLine) },
        confirmButton = {
            TextButton(onClick = { keep(written) }, enabled = written.isNotEmpty()) {
                Text(stringResource(Res.string.hifz_save))
            }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(Res.string.saved_cancel)) } },
    )
}

private const val MOST_LETTERS = 60
